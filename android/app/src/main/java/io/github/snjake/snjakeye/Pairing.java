package io.github.snjake.snjakeye;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.DataInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Locale;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

final class Pairing {
    private static final String ALIAS = "SnJakEye";

    static SSLContext context() throws GeneralSecurityException, IOException {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        if (!keys.containsAlias(ALIAS)) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384,
                            KeyProperties.DIGEST_SHA512).build());
            generator.generateKeyPair();
        }
        KeyManagerFactory managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(keys, null);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(managers.getKeyManagers(), null, null);
        return context;
    }

    static String code(SSLSocket peer, DataInputStream input) throws Exception {
        if (input.readInt() != 0x534a4531) throw new IOException("Unknown protocol");
        byte[] nonce = new byte[32];
        input.readFully(nonce);
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        hash.update(peer.getSession().getLocalCertificates()[0].getEncoded());
        byte[] digest = hash.digest(nonce);
        return String.format(Locale.ROOT, "%02X%02X%02X  %02X%02X%02X",
                digest[0], digest[1], digest[2], digest[3], digest[4], digest[5]);
    }
}
