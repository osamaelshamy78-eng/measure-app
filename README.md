# مقاس (Measure)

تطبيق أندرويد بيقيس الأطوال والمساحات بالكاميرا (ARCore): طول حاجة، مساحة أوضة أو أرض بالأركان، مساحة حيطة، وحاسبة مساحات وتحويل وحدات.

## تنزيله على الموبايل
1. انقل ملف `app-debug.apk` للموبايل.
2. افتحه، ولو طلب "السماح بالتثبيت من مصادر غير معروفة" وافق.
3. الموبايل لازم يكون بيدعم ARCore (Google Play Services for AR).

## Build
```
./scripts/setup-android-sdk.sh
./gradlew test assembleDebug
```
The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
