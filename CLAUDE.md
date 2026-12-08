# CLAUDE.md — Mawaqit Home

> ذاكرة المشروع لـ Claude. اقرأها كاملة قبل أي عمل، وحدّثها في نهاية كل مهمة (انظر «قاعدة التحديث» بالأسفل).
> آخر تحديث: 2026-12-08 · Android `2.1.80` (رقم البناء من CI) · Samsung TV `tizen 1.7.3`
> 🗺️ **المرجع الشامل لكل التطبيقات:** `Moh-F/App-Template/docs/PROJECTS_OVERVIEW.md` (المصدر الوحيد). عند أي تغيير في هذا التطبيق (إصدار، ميزة، قرار، مشكلة مفتوحة) حدّث سطره هناك أيضاً بـ PR صغير على App-Template.

## قواعد العمل الثابتة (متفق عليها مع Moh)
- الرد دائماً بالعربية. الكود و commits و PRs بالإنجليزية، ونصوص الواجهة ar (أساسية) + en + de.
- لا تطلب ولا تعرض أي مفتاح أو كلمة مرور. ما لا يستطيع Claude فعله (secrets، شهادات Samsung، التثبيت على الأجهزة) → أعطِ Moh أوامر PowerShell جاهزة للنسخ مع شكل النتيجة الصحيحة.
- لا يوجد Android SDK في بيئة Claude: CI هو المترجم. ادفع، اقرأ سجل CI، أصلح.
- قل بوضوح ما تم اختباره وما لم يُختبر (مثلاً: «بُني أخضر على CI؛ لم يُجرَّب على جهاز»).
- كل تغيير عبر PR إلى `main`، ونهاية كل PR قسم `Tested` / `Not tested`.
- كل تغيير بصري يُضاف كخيار في الإعدادات (يُعدّل من الريموت أو صفحة الجوال بدون بناء جديد).

## ما هو التطبيق
شاشة رئيسية (Launcher) حيّة لأوقات الصلاة لأجهزة Fire TV / Google TV / شاشات Android:
صفحة mawaqit.net للمسجد في الخلفية (WebView) + مربعات تطبيقات + ساعة + طقس + أذان + إقامة + أذكار + قرآن + حافظ شاشة.
ونسخة منفصلة لتلفزيونات Samsung (Tizen) في `tizen/` بلوحة أوقات مرسومة بالكامل.

## التقنية والبنية
- **Android:** Java (ليس Kotlin، وليس مبنياً من App-Template). `app/src/main/java/com/moh/mawaqithome/`
  - `MainActivity.java` (ضخم، كل الواجهة والقوائم والإعدادات)، `AdhanReceiver`/`WakeScheduler` (منبّهات دقيقة)، `QuranPlayer`/`QuranSched`،
    `HomeWatch` (Accessibility لالتقاط زر Home)، `SaverDream` (DreamService)، `MiniAdb`/`AdbShell` (عميل ADB خاص على الجهاز نفسه)،
    `SleepUtil`/`WakeUtil` (HDMI-CEC + Alexa)، `HaHook` (Home Assistant webhook)، `RemoteSync` (مزامنة الإعدادات عبر GitHub)،
    `LogCloud` (رفع السجل)، `Stats` (لوحة التحكم المشتركة)، `Redact` (حذف البيانات الحساسة قبل الإرسال)، `Updater`، `PhoneServer` (صفحة الجوال على LAN).
  - `applicationId com.moh.mawaqithome` · `minSdk 22` · `targetSdk 28` (مقصود: تثبيت جانبي على Fire OS 6).
  - `versionName = 2.1.<run_number>` و `versionCode = 100 + run` — الرقم يأتي تلقائياً من رقم تشغيل CI.
- **Samsung TV (Tizen 3.0+, Chromium 47):** `tizen/` تطبيق ويب `.wgt` بـ ES5 فقط (لا `let`/arrow/CSS variables/flex gap).
  `tizen/js/{app,core,data,menu,player,store,ui,sync}.js` (+ `crypto.js`, `qrcode.js` منقولان من FA IPTV)، الإصدار في `tizen/config.xml`، سجل التغييرات `tizen/CHANGELOG.md`، شرح التثبيت `tizen/README-AR.md`.
  اختبارات: `node tizen-test/core.test.js` و `node tizen-test/sync.test.js` و `QUICK=1 node tizen-test/e2e.js` و `node tizen-test/sync-e2e.js` (Playwright/Chromium).
- **صفحات GitHub Pages:** `docs/remote/` (لوحة تحكم عن بُعد للإعدادات)، `docs/logs/` (عارض السجلات).
- `audio/` مكتبة أذان/دعاء/أذكار مدمجة. `tools/stamp_icon.py` يطبع رقم الإصدار على الأيقونة، `tools/moon_texture.py`.

## البناء والإصدار
- `build.yml`: كل push إلى `main` (ما عدا `tizen/**`) → APK موقّع → يحذف ويعيد إنشاء release باسم **`latest`** (ملاحظاته فيها `versionCode=N`) والتحديث الداخلي يقرأه.
  الأسرار: `KEYSTORE_B64`, `KEYSTORE_PASSWORD`. بدونها: compile check فقط. تغيير `CLAUDE.md` وحده لا يبني APK جديداً.
- `pr-check.yml`: يبني debug لكل PR.
- `tizen.yml` + `tizen-release.yml`: كل دمج يغيّر `tizen/` ورقم `config.xml` بدون release → يختبر ويوقّع وينشر `tizen-vX.Y.Z` (لا يُعلَّم latest).
  شهادات Samsung أُضيفت كأسرار 12-06 (`TIZEN_AUTHOR_P12_B64`, `TIZEN_DISTRIBUTOR_P12_B64`, `TIZEN_AUTHOR_PASSWORD`, `TIZEN_DISTRIBUTOR_PASSWORD`، نفس شهادة FA IPTV من `%USERPROFILE%\SamsungCertificate\FA`). التثبيت: `tizen/tools/install-tv.ps1 -TvIp <ip>`.

## ما تم إنجازه (مختصر زمني)
- **2026-11-19 → 11-22 (v2.2–2.6):** Launcher حي، CI موقّع، دايلوجات خاصة (إصلاح القص على Fire OS)، عميل ADB خاص بدل dadb، شاشة بداية بتقدم، خلفيات فيديو/صور (Pixabay/Wikimedia/Pexels)، بطاقة طقس مفصلة، ملفات شخصية ونسخ احتياطي، 9 خطوط عربية.
- **11-24 → 11-25:** أذان بمنبّه دقيق ومكتبة أصوات offline، دعاء بعد الأذان مع تتبع الكلمات، أذان الفجر والجمعة، قرآن مجدول آية آية، بطاقة العدّ التنازلي، مزامنة الإعدادات عبر GitHub + لوحة ويب.
- **11-26 → 11-27:** شارة ما قبل الأذان، إيقاظ الشاشة، Home watch (Accessibility)، الإقامة (معطّلة افتراضياً)، أذكار الصباح/المساء/النوم بالصوت، مناسبات هجرية، Home Assistant webhook، تعتيم ليلي، العودة للتطبيق السابق بعد الأذان.
- **11-28 → 11-29:** تلاوة بلا فجوات، سجل أخطاء أونلاين (GitHub) + عارض، تحديث ذاتي على Android 14 عبر `/data/local/tmp`، Alexa route (Virtual Smart Home) قبل كل صلاة، HDMI-CEC، كشف المنصة ووضع تلفاز محلي لكل جهاز (لا يُزامَن).
- **11-30:** حافظ شاشة DreamService، لوحة التحكم المشتركة (إحصاءات مجهولة + رسالة/تحديث إجباري/حظر)، تقارير الأخطاء + feature flags (#1)، نسخة Samsung Tizen (#2) وإصدارها التلقائي (#3).
- **12-01:** Tizen 1.1.0 — لوحة صلاة متحركة جديدة كافتراضي (mawaqit.net يرفض العرض داخل iframe على التلفاز)، اختبار الفتح التلقائي (#4).
- **12-05:** دُمج #5: سكربت `tizen/tools/tv-apps.ps1` (قائمة تطبيقات التلفاز، وحذف تطبيقات المصنع المكتوبة في `tv-remove.txt` فقط بعد YES، يرفض حزم النظام و Mawaqit/FA IPTV) + ملاحظات الفتح التلقائي عند تشغيل التلفاز في `tizen/README-AR.md`.
- **12-06:** أُضيفت شهادات Samsung كأسرار؛ إصلاح قراءة الإصدار في `tizen-release.yml` → أول إصدار `tizen-v1.3.0`.
- **12-06:** Tizen 1.4.0 — أرقام بعرض ثابت (`UI.num`)، أوقات على شريط المشغّل (بداية/نهاية/مع المؤشر)، الشروق والجمعة بجانب الساعة (`b_side`)، خلفية صور تتبدّل (`photo_*`: Wikimedia/Bing/روابط، بدون مفاتيح).
- **12-06:** Tizen 1.5.0 — ثيمات حسب وقت الصلاة (`theme_mode`)، حلقة عدّ تنازلي (`ring_on`)، خطوط المسيري/القاهرة/ريم كوفي (`font_names`, `font_digits`، woff من fontsource بـ unicode-range)، انتقالات ناعمة (`anim_on`، `UI.show` يُخفي عناصر `.fx` بعد تلاشٍ)، وضع رمضان (`ram_mode`, `ram_imsak`، `imsakNbMinBeforeFajr` من المسجد).
- **12-06:** Tizen 1.6.0 — التلفاز ينضم لمزامنة GitHub نفسها (`sync/settings.json` + أوامر `sync/cmds.json` من `docs/remote`)، ربط بـ QR (المستودع والمفتاح مشفّران AES-GCM عبر relay لوحة `apps-dashboard`).
  Android: `SamsungTv.java` — قبل كل صلاة (مع حدث Alexa/CEC في `HaHook`، المهلة `alexa_lead`) إذا كان تلفاز Samsung مطفأً: Wake-on-LAN ثم `POST :8001/api/v2/applications/MwqtHomeTv.MawaqitHome`. الإعداد في «🔊 تشغيل التلفاز قبل الأذان»، المفاتيح `stv_*` محلية لا تُزامن.
  12-06 (بعده): Google TV و Fire Stick موصولان بنفس تلفاز Samsung. مع `stv_on`: الإيقاظ بـ HDMI-CEC (ضغطة واحدة) و/أو WoL ثم فتح تطبيق Tizen (3 محاولات)، والجهاز النائم لا يوقظ شاشته في `WakeReceiver`/`AdhanReceiver` ولا يرسل one-touch-play (وإلا يسحب التلفاز لمنفذه بعيداً عن تطبيق Mawaqit).
- **12-06:** الأذان لا ينتظر الإنترنت: Android يشغّل الصوت من الجهاز (نسخ تلقائي للأصوات المختارة إلى `audio/cache` و `audio/lib`، وإلا أذان/دعاء مدمج في `res/raw`، ومهلة 6 ث للبث العالق)؛ خدمة `KeepAlive` (foreground + Wi-Fi lock) تُبقي النت شغّالاً بالخلفية والشاشة مطفأة، مع طلب الاستثناء من توفير البطارية على الجوال. Tizen 1.3.1: أذان مدمج عند انقطاع النت أو تعليق البث + فحص رجوع الاتصال كل 10 ث بعد الاستيقاظ.
- **12-07:** إصلاح «التلفاز يصحى بس ما يفتح مواقيت»: أول one-touch-play بعد الاستعداد بينتهي مهلته، فصار `SamsungTv.wakeAndOpen` يكرّر HDMI-CEC كل 10 ث (حد 50 ث) لحد ما يرد التلفاز على `:8001` (مهلة 90 ث)، ثم يفتح التطبيق بطريقتين: REST و WebSocket `ed.apps.launch` (قد يسأل التلفاز «السماح» أول مرة)، ويعيد الفتح مرتين بعدها. «تجربة الآن» والتلفاز شغّال صار يفتح التطبيق (لاختبار الفتح لحاله). المهلة قبل الصلاة لا تقل عن 120 ث مع `stv_on` (`HaHook.lead`).
- **12-08:** Tizen 1.7.0 — `Snd` في `player.js`: الأصوات تُحمَّل كاملة بـ XHR وتُشغَّل من الذاكرة (blob، نوع `audio/mpeg`). الأذان يُحمَّل قبل الصلاة بـ 15 د ويُجهَّز في `aMain` قبل 20 ث (`Player.announce`، الشاشة لا تتغير حتى رسالة «سيُرفع») ويبدأ في ثانيته؛ «تجربة الأذان» عبر `Player.testAdhan`. القرآن: `aMain`/`aDua` يتناوبان والآية التالية جاهزة، `q_join` (محلي، 200 ملّي ث) يقصّ آخر الملف، والعفاسي بديل أخير إذا فشل القارئ. «بعد» يمين العداد، أيقونة 512×423 RGB (`tools/tizen_icon.py`)، نصوص إعدادات أوضح.
- **12-08:** Tizen 1.7.1 — إصلاح انحدار 1.7.0: مشغّل التلفاز لا يشغّل `blob:` (القرآن بقي «جاري التحميل» بلا صوت). `Snd.MEM = false`: التشغيل من الرابط مباشرة، والآية التالية محمّلة مسبقاً في المشغّل الثاني، والأذان يُجهَّز في `aMain` قبل 20 ث.
- **12-08:** Tizen 1.7.2 — فُحص على التلفاز عبر Web Inspector (`sdb shell 0 debug`): التلفاز يشغّل `<audio>` واحداً؛ `load()` على الثاني يوقف الأول بلا خطأ، و`blob:` يعطي err=4. `P.DUAL = false`: مشغّل واحد للقرآن. Web Audio موجود ويفكّ mp3 (`decodeAudioData`) — طريق ممكن للتلاوة المتصلة لاحقاً.
- **12-08:** Tizen 1.7.3 — أيقونة مربعة 512×512 (`tools/tizen_icon.py`)؛ 512×423 كانت تظهر ممطوطة في شريط التطبيقات.
- **12-04:** اسم الجهاز الحالي أعلى الشاشة (Android + Tizen 1.2.0, #6)؛ Tizen 1.3.0: إعادة تصميم الإعدادات، وقت القرآن الثابت، إصلاح العجمي، قسم «التلفاز والريموت» (#7).

## قرارات متفق عليها
- أوقات الصلاة من `confData.times` في صفحة mawaqit، والبديل Aladhan (طريقة Diyanet).
- لا تعتيم ولا سواد حول الأذان (من 5 د قبل إلى 20 د بعد). تحريك بكسل لحماية OLED.
- عند تفعيل «الأذان على تطبيق تلفاز Samsung» (`stv_on`) تطبيق Tizen هو من يؤذّن، وأجهزة Android الموصولة بالتلفاز لا تسحب المنفذ أبداً.
- وضع التلفاز (none / HDMI-CEC / Alexa / both) وإعداد تلفاز Samsung (`stv_*`) **محلي لكل جهاز ولا يُزامن أبداً**. إيقاظ Samsung لا يفعل شيئاً إذا كان التلفاز يعمل (لا يقطع ما يُشاهَد).
- بعد الأذان/القرآن: العودة للتطبيق السابق الحقيقي، لا لشاشة النظام.
- الأرقام: أرقام بعرض ثابت (tabular) وفرض LTR داخل النص العربي لمنع انعكاس الأرقام. على Tizen: كل رقم بيتحرك يمر عبر `UI.num`/`UI.setNum` (كل خانة بصندوق عرضه ثابت؛ Tajawal أرقامه متناسبة و Chromium 47 يتجاهل font-variant-numeric).
- الأرقام: أرقام بعرض ثابت (tabular) وفرض LTR داخل النص العربي لمنع انعكاس الأرقام.
- الأذان لا يعتمد على الشبكة أبداً: مصدر محلي أولاً، ثم الأذان المدمج (Android `res/raw/adhan_offline*.mp3`، Tizen `audio/`). العمل بالخلفية (`bg_keep`) مفعّل افتراضياً ومحلي لكل جهاز.
- أخطاء الشبكة (IOException) تبقى في السجل المحلي فقط ولا تُرسل للوحة.
- Tizen: زر Back يُبقي التطبيق ظاهراً افتراضياً (ليبقى «آخر تطبيق» عند تشغيل التلفاز). أزرار الصوت/القنوات لا تُبتلع أبداً.
- Tizen لا يمكنه: استبدال Launcher، ADB/CEC، إيقاظ التلفاز، Alexa، قراءة قائمة التطبيقات، التحديث الذاتي (حتى الآن)، **ولا فتح خادم على الشبكة المحلية** (لذلك التحكم من الجوال يمر عبر مستودع المزامنة).
- Tizen: لا `blob:` للصوت أبداً (err=4 على UE50MU6170)، ولا `src`/`load()` على `<audio>` ثانٍ أثناء تشغيل الأول (يوقفه بلا خطأ). للفحص على التلفاز: `sdb shell 0 debug MwqtHomeTv.MawaqitHome` ثم Chrome DevTools protocol. الأذان يُجهَّز بالرابط في `aMain` قبل 20 ث والصوت يبدأ قبل أي عمل على الشاشة. أيقونة Tizen في `config.xml` مربعة 512×512 بدون شفافية (الـ launcher يمطّ أي مقاس غير مربع؛ 512×423 لصفحة المتجر فقط).
- مزامنة Tizen ↔ Android: تُزامن فقط المفاتيح بنفس النوع والمعنى (قائمة `LOCAL` و `RENAME` في `tizen/js/sync.js`). التلفاز لا يغيّر نوع JSON لمفتاح يملكه Android (وإلا `ClassCastException` في `SharedPreferences`)، ويُبقي مفاتيح Android كما هي عند الكتابة.

## مفتوح / معروف
- `tv-apps.ps1`: حذف e-Manual جُرِّب على UE50MU6170؛ بقية الحزم لم تُجرَّب.
- الإصدار يُقرأ من `tizen/config.xml` بـ node (وسم `<widget>` على عدة أسطر؛ grep السابق أعاد رقماً فارغاً).
- Tizen 1.3.0: لم يُجرَّب على التلفاز الحقيقي (API الصوت، بث العجمي).
- Tizen 1.4.0: خلفية الصور (Wikimedia/Bing عبر XHR من التلفاز) ولوحة الأوقات الجديدة لم تُجرَّب على التلفاز؛ Bing لا يسمح بـ CORS في المتصفح لكن تطبيق Tizen (`access origin="*"`) لا يحتاجه.
- Tizen 1.5.0: الخطوط (woff + unicode-range) والحلقة (SVG stroke-dashoffset) والانتقالات لم تُجرَّب على Chromium 47 الحقيقي؛ وضع رمضان مُختبر بالوحدات والمعاينة فقط.
- Tizen 1.7.0: الأذان الدقيق، التلاوة المتصلة (مشغّلان + `q_join`)، العجمي، والأيقونة الجديدة جُرّبت في Chromium فقط. ملف `audio/adhan/Islam_Sobhi.mp3` يبدو أذاناً (≈12 مقطعاً، 2:53) لكن لم يُسمع؛ إذا بقي «صوت غير أذان» بعد 1.7.0 فالمشكلة في الملف نفسه. everyayah محجوب في بيئة Claude فلم يُقس سكوت آخر الآيات.
- Tizen 1.6.0: الربط والمزامنة جُرّبا في Chromium فقط (GitHub والـ relay وهميان)؛ لم يُجرَّب على التلفاز.
- إيقاظ Samsung: HDMI-CEC من Google TV يوقظ التلفاز (جُرِّب 12-07). WoL فشل بكل صلوات 12-07 (غالباً «Power On with Mobile» مطفأ). فتح التطبيق عبر REST/WS على موديل 2017 لم يُؤكَّد بعد.
- الأذان بدون نت + `KeepAlive` بالخلفية (12-06): لم يُجرَّب على جهاز بعد (S24+ مع توفير البطارية، Fire TV، Google TV، Tizen بعد standby).
- لا يوجد `CHANGELOG.md` لنسخة Android (الإصدار يُرقَّم تلقائياً).

## العلاقة بالتطبيقات الأخرى
- `Moh-F/mawaqit-sync` (خاص): ملف `sync/settings.json` للإعدادات المشتركة + `logs/<اسم الجهاز>.txt` (السجلات المرفوعة).
- لوحة التحكم المشتركة في `Moh-F/FA-IPTV/dashboard` (`/v1/ping`, `/v1/report`).
- `Moh-F/Mawaqit-Alathan` تطبيق أوقات منفصل (Kotlin) بنفس الفكرة لكن مرسوم بالكامل.
- `Moh-F/Device-Agent` نقل `MiniAdb` من هذا المستودع.
- الأجهزة: Fire TV Stick 4K (AFTMM, Fire OS 6)، Skyworth UHD Google TV Stick (Android 14)، Galaxy S24+ (SM-S926B)، Samsung UE50MU6170 (2017, Tizen 3.0).

## قاعدة التحديث (إلزامية)
في نهاية كل مهمة/PR: حدّث «آخر تحديث» والإصدار، أضف سطراً في «ما تم إنجازه»، وانقل أي قرار جديد اتفقنا عليه إلى «قرارات متفق عليها»، وحدّث «مفتوح / معروف». التعديل يكون ضمن نفس الـ PR.
