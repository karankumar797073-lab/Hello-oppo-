# JARVIS AI — शून्य से Android प्रोजेक्ट

यह एक शुरुआती native Android प्रोजेक्ट है। इसे GitHub Actions से Debug APK में build किया जा सकता है।

## फोन से GitHub Actions पर APK बनाना

1. ZIP डाउनलोड करके Extract करें।
2. GitHub पर नया repository बनाएँ: `JARVIS-AI`।
3. ZIP की अंदर की सभी फाइलें repository के root में upload करें। ध्यान दें: `.github/workflows/build.yml` भी अपलोड हो।
4. GitHub repository में Actions खोलें और workflow enable करें।
5. `Build JARVIS AI APK` workflow खोलकर `Run workflow` दबाएँ।
6. सफल होने पर workflow run के नीचे Artifacts में `JARVIS-AI-debug-APK` डाउनलोड करें।
7. ZIP extract करके `app-debug.apk` फोन में install करें। Android पूछे तो केवल अपने GitHub build से आई APK के लिए install permission दें।

## इस शुरुआती build में क्या है

- Native Android ऐप।
- Offline command handling (इंटरनेट पैनल, Bluetooth settings, torch, volume, alarm, settings, installed app launch)।
- Local memory SharedPreferences में फोन पर रहती है।
- हिंदी speech input Android के speech-recognition provider से माँगा जाता है; `EXTRA_PREFER_OFFLINE` केवल preference है, हर फोन पर offline recognition की गारंटी नहीं।
- Android Text-to-Speech से जवाब।
- Offline/Online mode switch; Online मोड में फोन कमांड रोकता है।

## अभी शामिल नहीं है — इसे पूरा JARVIS न समझें

- Gemini API का वास्तविक कनेक्शन।
- फोन पर चलने वाला GGUF/local LLM।
- हमेशा सुनने वाला Hey JARVIS wake-word service।
- Speaker verification (सिर्फ मालिक की आवाज पहचानना)।
- Encrypted database / Android Keystore integration।
- पूर्ण phone control। Android 14 कुछ कामों जैसे Wi-Fi/mobile data toggle को सामान्य ऐप से सीधे करने नहीं देता; सिस्टम पैनल या user confirmation जरूरी हो सकती है।

ये सुविधाएँ अलग-अलग सुरक्षित चरणों में जोड़नी होंगी। इस ZIP में इन्हें पूरा होने का झूठा दावा नहीं किया गया है।

## महत्त्वपूर्ण सीमाएँ और सुरक्षा

- कोई भी Android APK को 100% copy/reverse-engineering से नहीं बचा सकता। Release signing, R8, secure storage और permissions आगे जोड़ने होंगे।
- अभी यह debug APK बनाता है; Play Store/release signing नहीं।
- `allowBackup=false` रखा गया है। निजी जानकारी न डालें जब तक encryption/key management वाला चरण पूरा न हो।
- Microphone permission ऐप के भीतर पहली बार माँगी जाती है।
- Wi-Fi/Internet command Android का Internet panel खोलती है; ऐप स्वयं mobile data/Wi-Fi toggle नहीं करता।

## Build configuration

- Android Gradle Plugin 8.7.3
- Gradle 8.9
- JDK 17
- Kotlin 2.0.21
- compileSdk 35 / minSdk 26
