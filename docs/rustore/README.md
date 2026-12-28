# SnJakEye для RuStore

В [консоли RuStore](https://console.rustore.ru/) создайте мобильное приложение и загрузите **SnJakEye-1.1.0.apk** из распакованного комплекта. В ZIP собраны все материалы для заполнения формы. В поле установочного файла нужен только APK.

## Карточка

| Поле | Рекомендуемое значение |
| --- | --- |
| Название | SnJakEye |
| Пакет | `io.github.snjake.snjakeye` |
| Версия | 1.1.0, код версии 2 |
| Устройства | Телефоны и планшеты с камерой, Android 8.0 и новее (API 26), целевой API 36 |
| Категория | [Полезные инструменты](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/category) |
| [Возрастная категория](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/age-restrictions) | Предлагается 0+. Проверьте при заполнении анкеты. Приложение общего назначения |
| [Поисковые теги](https://www.rustore.ru/help/work-with-rustore-api/api-upload-publication-app/app-tag-list) | Потоковое видео, Видеозвонки |
| Распространение | Бесплатно, без рекламы, подписок и встроенных покупок |
| Краткое и полное описание | [short.txt](short.txt) и [description.txt](description.txt) |
| Что нового | [changes.txt](changes.txt), если это поле доступно |
| Вопросы и ответы | [faq.txt](faq.txt). Каждая пара занимает две строки |
| Иконка | [icon.png](icon.png), PNG 512 × 512 |
| Скриншоты для телефона | Вертикальные PNG 1080 × 1920 из папки [screenshots](screenshots/), по порядку от 01 до 04 |
| Сайт | https://github.com/SnJake/SnJakEye |
| Поддержка | Введите свой публичный email в консоли. В приложении открывается [GitHub Issues](https://github.com/SnJake/SnJakEye/issues) |
| Политика конфиденциальности | https://github.com/SnJake/SnJakEye/blob/main/docs/privacy/ru.md |
| Доступ для модератора | Без регистрации. Вставьте [инструкцию для проверки](moderation.txt) в комментарий для модератора |

Скриншоты показывают подключение по Wi-Fi, инструкцию для Windows, активную передачу по USB и первый запуск. Для съёмки использован эмулятор Android 15 с виртуальной камерой.

## Данные и разрешения

Сверьте [предзаполненные типы данных](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/declare-app-permissions/data-categories) с поведением приложения. Учтите **Фото и видео → Видео**. Даже при локальном подключении кадры покидают телефон.

Цель передачи — работа веб-камеры. Пользователь подтверждает подключение к своему ПК. Кадры передаются по TLS через локальную сеть или туннель ADB. На ПК их получают приложения, открывшие виртуальную камеру. SnJakEye обрабатывает кадры в памяти, не сохраняет записи и не отправляет поток разработчику. Микрофон, галерея, аккаунты и рекламные идентификаторы не используются. Локальный IP нужен для связи с ПК. При отправке ссылки в выбранное приложение передаётся публичный URL архива.

Используйте следующие пояснения, если консоль попросит [обосновать разрешения](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/declare-app-permissions/how-to-declare-permissions).

| Разрешение | Обоснование |
| --- | --- |
| `CAMERA` | Показываем предпросмотр с основной или фронтальной камеры. После сверки кода и подтверждения пользователя передаём изображение на его компьютер. |
| `INTERNET` | Принимаем зашифрованное соединение с ПК по локальной сети или через локальный туннель USB. Передаём кадры и команды смены камеры. |
| `ACCESS_NETWORK_STATE` | Определяем доступность Wi-Fi и локальный IPv4-адрес телефона, который пользователь вводит на компьютере. |

Собственное разрешение пакета с окончанием `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` добавляет AndroidX для внутренних получателей событий. Оно ограничено подписью приложения.

## Перед отправкой

1. Укажите актуальные контакты ответственного за обработку данных. Проверьте их соответствие политике, которую можно прочитать в приложении в разделе «О данных».
2. Проверьте с ПК [ссылку на клиент Windows](https://github.com/SnJake/SnJakEye/releases/latest/download/SnJakEye-Windows-x64.zip). В каждом новом основном релизе GitHub сохраняйте имя файла `SnJakEye-Windows-x64.zip`, иначе ссылка из Android перестанет работать.
3. Проверьте порядок скриншотов и отображение текста в черновике. Сверьтесь с [инструкцией по публикации](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication) и [требованиями к приложениям](https://www.rustore.ru/help/developers/publishing-and-verifying-apps/requirement-apps).
4. Для следующего обновления увеличьте `versionCode`, обновите тексты и сохраните тот же ключ подписи. Для сборки комплекта из корня репозитория запустите `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\prepare-rustore.ps1`. Ключ и пароль должны оставаться вне репозитория и комплекта.
