# CBT Journal

Offline-журнал когнитивно-поведенческой терапии для Android. Голосовой ввод (sherpa-onnx STT) + структурирование записи через on-device LLM (llama.cpp).

## Требования

- Docker + Docker Compose
- ~4 GB свободного места (Android SDK + Gradle кэш)

## Сборка

### Debug APK

```bash
docker compose run --rm builder assembleDebug
```

Результат: `app/build/outputs/apk/debug/app-debug.apk`

Debug APK подписан автоматически debug-ключом Android SDK. Можно сразу ставить на устройство через `adb install`.

### Release APK (подписанный)

1. Сгенерировать keystore (один раз):

```bash
keytool -genkey -v \
  -keystore cbtjournal.jks \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -alias cbtjournal \
  -storepass <STORE_PASSWORD> \
  -keypass <KEY_PASSWORD>
```

2. Собрать release:

```bash
docker compose run --rm builder assembleRelease
```

Результат: `app/build/outputs/apk/release/app-release-unsigned.apk`

3. Подписать APK:

```bash
# Выровнять
zipalign -v -p 4 \
  app/build/outputs/apk/release/app-release-unsigned.apk \
  app-release-aligned.apk

# Подписать
apksigner sign \
  --ks cbtjournal.jks \
  --ks-key-alias cbtjournal \
  --out app-release.apk \
  app-release-aligned.apk

# Проверить подпись
apksigner verify --verbose app-release.apk
```

Финальный APK: `app-release.apk`

### Альтернатива: signing config в Gradle

Вместо ручной подписи можно добавить `signingConfigs` в `app/build.gradle.kts`:

```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file("../cbtjournal.jks")
            storePassword = System.getenv("STORE_PASSWORD")
            keyAlias = "cbtjournal"
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // ...
        }
    }
}
```

Тогда `assembleRelease` сразу выдаст подписанный APK:

```bash
STORE_PASSWORD=xxx KEY_PASSWORD=xxx docker compose run --rm builder assembleRelease
```

Результат: `app/build/outputs/apk/release/app-release.apk`

## Установка на устройство

```bash
adb install app-release.apk
```

Или через `adb install app/build/outputs/apk/debug/app-debug.apk` для debug-версии.

## Другие команды Gradle

```bash
# Только компиляция (без упаковки APK)
docker compose run --rm builder compileDebugKotlin

# Очистка
docker compose run --rm builder clean

# Все задачи
docker compose run --rm builder tasks
```
