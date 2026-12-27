package io.github.snjake.snjakeye;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;

import java.net.Inet4Address;
import java.util.Objects;

final class WifiAddress extends ConnectivityManager.NetworkCallback {
    private final ConnectivityManager manager;
    private final Runnable changed;
    private Network network;
    private Inet4Address current;

    WifiAddress(Context context, Runnable changed) {
        manager = context.getSystemService(ConnectivityManager.class);
        this.changed = changed;
        // A VPN can also report TRANSPORT_WIFI when Wi-Fi is its underlying network.
        NetworkRequest request = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build();
        manager.registerNetworkCallback(request, this, new Handler(Looper.getMainLooper()));
    }

    Inet4Address get() { return current; }
    void release() { manager.unregisterNetworkCallback(this); }

    @Override public void onLinkPropertiesChanged(Network source, LinkProperties properties) {
        for (LinkAddress link : properties.getLinkAddresses()) {
            if (link.getAddress() instanceof Inet4Address address && !address.isLinkLocalAddress()) {
                network = source;
                update(address);
                return;
            }
        }
        onLost(source);
    }

    @Override public void onLost(Network source) {
        if (source.equals(network)) update(null);
    }

    private void update(Inet4Address address) {
        if (Objects.equals(address, current)) return;
        current = address;
        changed.run();
    }
}
