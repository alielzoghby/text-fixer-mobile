# Text Fixer (Android)

نسخة الموبايل من [Text Fixer](https://github.com/alielzoghby/text-fixer)، بتكلّم نفس السيرفر [ai-text](https://github.com/alielzoghby/ai-text).

## الاستخدام
- **منيو التحديد (شغال على طول):** حدد نص في أي برنامج ← في المنيو اللي فيها Copy / Paste (أحيانًا تحت ⋮) دوس **✨ Fix** أو **✨ Translate** (مش Translate بتاع سامسونج).
  - في خانة كتابة: الجزء المتحدد بيتبدل بالنتيجة.
  - في نص للقراية بس (رسالة، صفحة): النتيجة بتظهر في نافذة فيها **Copy**.
  - **سامسونج بيخفيهم أول مرة:** في نفس المنيو دوس ⋮ ← **Manage apps** ← فعّل الاتنين Text Fixer (✨ Fix و ✨ Translate) ← Done، وحدد النص تاني.
- **الزرار العايم ✨ (اختياري):** من البرنامج ← Floating button ← فعّله، وبعدين Accessibility ← Installed apps ← **Text Fixer floating button**.
  - دوسة: يصحّح الجزء المتحدد، أو الخانة كلها لو مفيش تحديد.
  - دوسة طويلة: Shorten · Friendlier · More formal · Translate · Restore original.
  - لو كملت كتابة وهو بيصحّح، أو البرنامج مش بيسمح بتغيير النص، النتيجة بتتحط في الـ clipboard.
- **الإعدادات (جوه البرنامج):** عنوان السيرفر، المفتاح (`API_SECRET` بتاع السيرفر، بيتحفظ في تخزين البرنامج الخاص على الموبايل، مش في الـ repo)، الـ Tone، لغة الترجمة، و**Try it** للتجربة.

## إزاي بيتبني ويتحدّث (EAS)
- كل push على `main` بيشغّل `.eas/workflows/deploy.yml`:
  - تعديل JavaScript بس (`App.tsx` مثلًا) ← **EAS Update** يوصل للبرنامج المتسطّب لوحده (بيتحمّل في الخلفية ويشتغل المرة الجاية اللي تفتحه).
  - تعديل native (Kotlin في `modules/text-fixer-native`، أو `app.json`، أو الأيقونات في `assets/`، أو مكتبة native جديدة) ← **APK جديد** على EAS، تسطّبه من لينك الـ build.
- `runtimeVersion` بالـ fingerprint، فالتحديث مش بيروح لنسخة native مش متوافقة معاه.

## الكود
- `App.tsx` — شاشة الإعدادات.
- `modules/text-fixer-native/` — module محلي (Kotlin):
  - `ProcessTextActivity.kt` — Fix / Translate في منيو التحديد (`ACTION_PROCESS_TEXT`).
  - `BubbleService.kt` — الزرار العايم (AccessibilityService + overlay).
  - `Api.kt` — الطلبات للسيرفر (`/fix-text`، `/translate-text`، `/models`) بالـ `X-API-Key`.
  - `Prefs.kt` — الإعدادات المشتركة.
- `npx tsc --noEmit` و`npx expo-doctor` قبل أي push. الـ Kotlin بيتبني على EAS (مفيش Android SDK محلي).
