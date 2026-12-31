# Mawaqit Home for Samsung TV

## 1.23.2
- Long surahs: the sound is decoded by the app itself into a few buffers that are used again and again, so the memory of a reading stays the same from the first ayah to the last.
- Going to a far ayah with Next (for example to the last ayah of al-Baqarah) loads only the ayah where you stop. Every ayah on the way was loaded before, which took four times the memory and could stop the player.
- If the TV closes the app in the middle of a scheduled reading, the app opens again within 3 minutes and the reading goes on from the same place.
- السور الطويلة: التطبيق يفك الصوت بنفسه في مساحة ذاكرة ثابتة يعيد استعمالها، فلا تكبر الذاكرة من أول آية إلى آخرها.
- الانتقال إلى آية بعيدة بزر التالي (مثل آخر آية في البقرة) يحمّل الآية التي تتوقف عندها فقط. كانت كل الآيات في الطريق تُحمَّل، فتأخذ أربعة أضعاف الذاكرة وقد يتوقف المشغّل.
- إذا أغلق التلفاز التطبيق أثناء قراءة مجدولة، يفتح وحده خلال 3 دقائق وتكمل القراءة من نفس المكان.

## 1.23.1
- "Returning to the last app…" no longer stays on the screen: it is gone before the app leaves, and ends by itself whatever happens.
- Coming back to the app after a long time no longer shows a black screen: the time in another app does not count as idle time any more, and the screen is light at once.
- If the TV does not bring the app up for the adhan or a scheduled reading while the sound already plays, the app opens itself (up to 3 tries).
- The home screen refreshes itself: after half an hour away, once a day while nobody uses it, and when the picture stands still; never close to an adhan or a reading. Settings > Look > Screen and cards: on/off, and "Refresh the home screen now".
- عبارة «جارٍ العودة لآخر تطبيق…» لا تبقى على الشاشة: تختفي قبل الخروج من التطبيق، وتنتهي وحدها مهما حدث.
- الرجوع للتطبيق بعد وقت طويل لا يعطي شاشة سوداء: الوقت في تطبيق آخر لا يُحسب خمولاً، والشاشة تضيء فوراً.
- إذا لم يُظهر التلفاز التطبيق وقت الأذان أو القراءة المجدولة والصوت يعمل، يفتح التطبيق نفسه (حتى 3 محاولات).
- الشاشة الرئيسية تتحدّث وحدها: بعد غياب نصف ساعة، ومرة كل يوم وهي بلا استخدام، وإذا تجمّدت الصورة، وليس قرب الأذان أو القراءة أبداً. وفي «الشاشة والبطاقات» خيار الإيقاف وزر «تحديث الشاشة الرئيسية الآن».

## 1.23.0
- Translation of the meanings under the ayah, off until you choose one: Quran → "Translation under the ayah" → language → translation. Ten languages, with the translations that QuranEnc.com publishes for each. The size of the translation has its own setting.
- The name of the translation, its version and QuranEnc.com are on the screen, and a new version replaces the old one by itself. Surahs read lately also show their translation without the internet. The recitation never waits for it.
- ترجمة المعاني تحت الآية، مطفأة حتى تختار واحدة: القرآن ← «ترجمة المعاني تحت الآية» ← اللغة ← الترجمة. عشر لغات، وفي كل لغة الترجمات التي ينشرها موقع QuranEnc.com. ولحجم الترجمة خيار مستقل.
- يظهر على الشاشة اسم الترجمة ورقم إصدارها ومصدرها، والإصدار الجديد يحلّ محل القديم وحده. السور التي قُرئت مؤخراً تظهر ترجمتها بلا إنترنت أيضاً، والتلاوة لا تنتظر الترجمة أبداً.

## 1.22.0
- Quran khatma (Settings > Quran > "ختمة القرآن"): choose how long it takes and when to read, and the TV divides the whole Quran over these times. Every reading goes on at the ayah where the last one stopped, also after Back, an adhan or switching the TV off, and ends at the end of a page of the Madinah mushaf. A reading that crosses into the next surah goes on by itself.
- It can start today, tomorrow or with the first of Ramadan. Missed readings are spread over the rest so it ends on time, or, if you prefer, the amount stays the same and it ends later. Own reciter and TV volume, a jump to any juz or surah, and a new khatma afterwards if you want one.
- A khatma reading and another reading or adhkar at the same time wait for each other.
- ختمة القرآن (الإعدادات ← القرآن الكريم ← «ختمة القرآن»): تختار المدة وأوقات القراءة، والتلفاز يقسّم القرآن كاملاً عليها. كل قراءة تكمل من الآية التي توقفت عندها، حتى بعد الرجوع أو الأذان أو إطفاء التلفاز، وتنتهي عند آخر صفحة من مصحف المدينة. وإذا وصلت لسورة جديدة تكمل وحدها.
- تبدأ اليوم أو غداً أو مع أول رمضان. ما يفوت يُوزَّع على الباقي فتنتهي في موعدها، أو يبقى المقدار ثابتاً وتتأخر النهاية. قارئ وصوت خاصان بها، والانتقال لأي جزء أو سورة، وختمة جديدة بعد الانتهاء لمن يريد.
- إذا جاء وقت قراءة أخرى أو أذكار أثناء ورد الختمة، ينتظر أحدهما الآخر.
- This TV has a permanent code (Settings > TV and remote) by which the developer knows it when helping. It is sent with the statistics, and not when they are switched off.
- لهذا التلفاز كود ثابت (الإعدادات ← التلفاز والريموت) يعرفه به المطوّر عند المساعدة. يُرسل مع الإحصاءات، ولا يُرسل إذا أُطفئت.

## 1.21.1
- "A certain app" after an event, and the apps of the strip, now work on TVs that do not show their app list to other apps (2017 models): the best-known apps are offered instead, with "Try opening it now". An app is opened with every id known for it until one works.
- «تطبيق معيّن» بعد الحدث، وتطبيقات الشريط، تعمل الآن على التلفاز الذي لا يعرض قائمة تطبيقاته (موديلات 2017): تظهر أشهر التطبيقات بدلاً منها، مع «جرّب فتحه الآن».

## 1.21.0
- Notifications over another app, on TVs that allow it: some minutes before a prayer (same time as the bubble) and at the prayer time when the app does not open itself for the adhan. Each has its own switch in Adhan → before the adhan. Not shown while the app is on the screen, where the bubble and the adhan already say it.
- "Try a TV notification" in the same page shows whether this TV allows it. Older models do not.
- إشعارات فوق التطبيقات الأخرى، على التلفازات التي تسمح بها: قبل الصلاة بنفس مهلة الفقاعة، ووقت الصلاة إذا كان التطبيق لا يفتح وحده للأذان. لكل منهما خيار في الأذان ← قبل الأذان.
- «تجربة إشعار التلفاز» في نفس الصفحة تبيّن هل يسمح هذا التلفاز بها. الموديلات الأقدم لا تسمح.

## 1.20.1
- Choosing the mosque with the phone: on the first start the TV shows a QR code. The phone page (Arabic, German, English) finds the mosque's page by city or name, takes the link of the mosque's page and sends it to the TV, encrypted. The link can still be typed with the remote. Same place in the settings: "رابط صفحة المسجد".
- Links of the mobile page and shared texts that contain the link are understood; a link that is no mosque page is refused.
- اختيار المسجد من الجوال: عند أول تشغيل يعرض التلفاز رمز QR، وصفحة الجوال تبحث عن المسجد باسمه أو مدينته، وتأخذ رابط صفحته وترسله مشفّراً للتلفاز. الكتابة بالريموت ما زالت ممكنة، ومن الإعدادات: «رابط صفحة المسجد».
- يُقبل رابط صفحة الجوال أو رسالة فيها الرابط، ويُرفض أي رابط ليس صفحة مسجد.

## 1.20.0
- Choose what happens when an event ends, separately for the adhan, the iqama and prayer, the scheduled Quran, the morning / evening adhkar and the sleep adhkar: stay on the home screen, go back to the last app, or open an app you pick from the TV's own list. Each row is in that event's settings page. Nothing changes until you choose.
- If a TV does not let the app read its app list, the picker says so and nothing is saved.
- Fix: after the spoken adhkar that follow the iqama, the TV could stay in the app instead of going back.
- اختر ماذا يحدث عند الانتهاء، لكل حدث لحاله: بعد الأذان، بعد الإقامة والصلاة، بعد القرآن المجدول، بعد أذكار الصباح والمساء، وبعد أذكار النوم. البقاء في الصفحة الرئيسية، أو العودة لآخر تطبيق، أو فتح تطبيق تختاره من قائمة تطبيقات التلفاز. كل خيار في صفحة إعدادات الحدث نفسه، ولا يتغير شيء حتى تختار.
- إذا لم يسمح التلفاز بقراءة قائمة تطبيقاته تظهر رسالة بذلك ولا يُحفظ شيء.
- إصلاح: بعد أذكار الصلاة الصوتية التي تلي الإقامة كان التلفاز قد يبقى في التطبيق بدل العودة.

## 1.19.0
- Settings: the adhan, the iqama and the Quran each have a tab of their own, and everything about one of them is inside its tab only. The long adhan list is split into short pages: sound and volume, before the adhan, the du'a, opening the app, after the adhan. The scheduled readings have their own page in the Quran tab.
- The adhkar after the prayer moved from the iqama to the adhkar tab. New tab for the mosque and its times. The position of the weather card is with the weather, that of the countdown card with the countdowns. Rows that appeared in two places now appear once.
- Every option and its saved value stays as it was.
- الإعدادات: صار للأذان تبويب، وللإقامة تبويب، وللقرآن تبويب، وكل ما يخص واحداً منها داخل تبويبه فقط. قائمة الأذان الطويلة صارت صفحات قصيرة: الصوت ومستواه، قبل الأذان، الدعاء، فتح التطبيق، بعد الأذان. وللقراءات المجدولة صفحة داخل تبويب القرآن.
- الأذكار بعد الصلاة انتقلت من الإقامة إلى تبويب الأذكار. تبويب جديد للمسجد والأوقات. موضع بطاقة الطقس مع الطقس، وموضع العدّادات مع العدّادات. وما كان مكرراً في مكانين صار في مكان واحد.
- كل الخيارات وقيمها المحفوظة بقيت كما هي.

## 1.18.0
- The app now speaks Arabic, German and English: menus, prayer board, dates, weather, messages. Settings > Look and fonts > Language; the screen changes at once. In German and English everything runs from left to right.
- A TV that already uses the app stays Arabic. A new installation follows the language of the TV (English if it is another one).
- The Quran, adhkar, du'a and the spoken sentence before the adhan stay Arabic. The language is set on each TV and is not synced.
- التطبيق الآن بالعربية والألمانية والإنجليزية: القوائم ولوحة الأوقات والتواريخ والطقس والرسائل. الإعدادات ← المظهر والخطوط ← اللغة، وتتبدّل الشاشة فوراً. في الألمانية والإنجليزية كل شيء من اليسار لليمين.
- التلفاز الذي يستخدم التطبيق الآن يبقى على العربية. التثبيت الجديد يتبع لغة التلفاز (وإلا الإنجليزية).
- القرآن والأذكار والدعاء والجملة المنطوقة قبل الأذان تبقى عربية. اللغة لكل تلفاز وحده ولا تُزامن.

## 1.14.3
- Fix: a long surah (al-Baqarah) stopped after about 50 minutes. Every ayah was decoded whole in the TV's memory, and the two-minute ayah 102 comes right there. Long ayahs are now decoded in pieces of about 15 seconds, joined without a seam, so memory stays low from the first ayah to the last.
- Fix: when the internet dropped during a reading, the ayahs that did not load were skipped one after the other to the end of the surah. The reading now waits ("لا يوجد اتصال بالإنترنت") and goes on at the same ayah when the connection is back. After 15 minutes without internet it ends.
- If the TV closes the app in the middle of a reading, opening it within 15 minutes goes on from the same place. Not after Back or a normal exit.
- إصلاح: السور الطويلة (البقرة) كانت تتوقف بعد حوالي 50 دقيقة، لأن كل آية كانت تُحمَّل كاملة في ذاكرة التلفاز، والآية 102 (دقيقتان) تأتي هناك تماماً. الآن تُقرأ الآيات الطويلة على مقاطع قصيرة متصلة بلا فاصل.
- إصلاح: عند انقطاع الإنترنت كانت الآيات تُتخطى حتى نهاية السورة. الآن تنتظر القراءة وتكمل من نفس الآية حين يعود الاتصال (وتنتهي بعد 15 دقيقة بلا إنترنت).
- إذا أغلق التلفاز التطبيق أثناء القراءة، ففتحه خلال 15 دقيقة يكمل من نفس الموضع.

## 1.14.2
- No built-in mosque any more: until the user enters the link of their own mosque there are no prayer times and no adhan, and the screen says how to choose one. A TV that already uses the app keeps its mosque, also after resetting the settings.
- Changing the mosque removes the old mosque's times and alarms at once, before the new page is read.
- لا مسجد مدمج بعد الآن: قبل أن يكتب المستخدم رابط مسجده لا أوقات ولا أذان، والشاشة تشرح كيف يختاره. التلفاز الذي يستخدم التطبيق الآن يبقى على مسجده، حتى بعد إعادة ضبط الإعدادات.
- تغيير المسجد يحذف أوقات المسجد السابق ومنبّهاته فوراً، قبل قراءة الصفحة الجديدة.

## 1.14.0
- Updates without a computer. The TV looks for a new version on GitHub every 30 minutes, downloads it silently and starts it when nobody uses the app and no adhan or reading is near. Or at once with one press: Settings → "تحديث التطبيق" → "تحديث الآن", or the update tile at the top of the strip. Settings and saved prayer times stay.
- A half download is never used, and a version that does not run is replaced by the installed one automatically. Starting never needs the internet.
- This version must be installed from the computer once more; later versions arrive by themselves (except rare ones that change the icon, permissions, fonts or built-in sounds; the TV then says so).
- التحديث صار بلا كومبيوتر: التلفاز يبحث عن نسخة جديدة على GitHub كل نصف ساعة، ينزّلها بصمت، ويبدأها حين لا يستخدم أحد التطبيق ولا يقترب أذان أو قراءة. أو فوراً بضغطة: الإعدادات ← «تحديث التطبيق» ← «تحديث الآن»، أو من أول مربع في الشريط. الإعدادات والأوقات المحفوظة تبقى.
- التحميل الناقص لا يُستخدم أبداً، والنسخة التي لا تعمل يرجع التطبيق عنها وحده للنسخة المثبّتة.
- هذه النسخة تحتاج تثبيتاً أخيراً من الكومبيوتر، وما بعدها يصل وحده (إلا نادراً عند تغيير الأيقونة أو الصلاحيات أو الخطوط أو الأصوات المدمجة، والتلفاز يخبرك).

## 1.13.1
- The TV app is now connected to the developer's dashboard like the Android app: anonymous statistics (random id, app version, TV model), messages from the developer, and the details of errors so they can be fixed. Never sent: the mosque, the place, web addresses or the sync key. Network errors stay on the TV. Switch it off under "التلفاز والريموت".
- A message never appears during the adhan, the Quran or the adhkar, or close to a prayer, and closes by itself after two minutes.
- التطبيق على التلفاز صار مربوطاً بلوحة المطوّر مثل نسخة Android: إحصاءات مجهولة، ورسائل من المطوّر، وتفاصيل الأخطاء حتى تُصلَّح. لا يُرسل المسجد ولا المكان ولا الروابط ولا مفتاح المزامنة. يمكن إيقافه من «التلفاز والريموت».

## 1.13.0
- Fix: the city on the weather card lost its German letters ("Saarbrucken"). The IP location service returns plain ASCII names; the app now asks the Open-Meteo geocoder once for the real spelling ("Saarbrücken"), also for a name already saved on the TV.
- The weather card always shows the time of its last update ("آخر تحديث: 14:30"), orange when it is older than 30 minutes. Setting `w_age` (on by default, synced with Android).
- Fix: the weather card no longer covers the Jumuah card beside the clock (it is narrower now).
- إصلاح: اسم المدينة في بطاقة الطقس كان بلا الأحرف الألمانية (Ä Ö Ü ß). الآن يظهر «Saarbrücken» كما يُكتب.
- بطاقة الطقس تعرض دائماً وقت آخر تحديث، وبالبرتقالي إذا مضى عليه أكثر من 30 دقيقة. يمكن إخفاؤه من «الطقس والموقع».
- إصلاح: بطاقة الطقس لم تعد تغطي بطاقة الجمعة بجانب الساعة (صارت أضيق).

## 1.12.0
- The adhan gets ready like an alarm clock: 20 s before, silently, the player loads the sound and confirms that it is ready. If it is not ready 6 s before the adhan, the built-in adhan takes its place in time (before, that was noticed only 6 s after the prayer time).
- Fix: sounds inside the app were loaded ahead but loaded again on the second of the adhan; now the prepared player just starts.
- The status page shows the last self-check and how long after the prayer time the last adhan sounded.
- الأذان يجهّز نفسه مثل ساعة المنبّه: قبل 20 ثانية وبلا صوت يُحمَّل الصوت ويتأكد المشغّل أنه جاهز، وإذا لم يجهز قبل 6 ثوانٍ يحلّ محلّه الأذان المدمج في وقته.
- إصلاح: الأصوات المدمجة كانت تُحمَّل مرة ثانية لحظة الأذان. الآن المشغّل الجاهز يبدأ فوراً.
- صفحة أوقات اليوم تعرض نتيجة آخر فحص جاهزية وبعد كم ثانية بدأ آخر أذان.

## 1.11.0
- A progress bar under "أذان …" while the adhan plays and under the du'a after it, with the time left and elapsed. A du'a without a sound follows its display time. Setting `adhan_bar` (on by default, synced with Android).
- خط تقدّم تحت عبارة «أذان …» طوال الأذان وتحت دعاء ما بعد الأذان، مع الوقت الباقي والمنقضي. يمكن إيقافه من إعدادات الأذان (`adhan_bar`، يُزامن مع Android).

## 1.10.3
- Fix: the About screen now displays the same version as the Samsung TV package (`1.10.3`).
- إصلاح: شاشة «حول التطبيق» تعرض الآن رقم الإصدار نفسه الموجود في حزمة تلفاز Samsung (`1.10.3`).

## 1.10.1
- New setting (Quran → scheduled readings): how long before a scheduled Quran reading or adhkar the app comes to the front, 1 s to 10 min, default 20 s (it was a fixed 30 s). The reading itself still starts at its time. Local to the device (`q_open_secs`, same key on Android).
- إعداد جديد في «القرآن الكريم ← القراءات المجدولة»: يظهر التطبيق قبل القراءة المجدولة والأذكار بـ 1 ث حتى 10 د (الافتراضي 20 ث، كان 30 ث ثابتة). القراءة نفسها تبدأ في وقتها.

## 1.10.0
- Before a scheduled Quran / adhkar reading a notice shows at the top: "سوف تبدأ قراءة سورة الكهف بعد قليل 00:20" with a countdown. It shows for the same lead time as "open the app before a scheduled reading" (`q_open_secs`, 1 s to 10 min, default 20 s) and goes away when the reading starts.
- At the end of every adhan or scheduled reading: "جارٍ العودة لآخر تطبيق مفتوح…" (or "…للشاشة الرئيسية") for a moment before going back. Setting `ret_notice` (synced with Android).
- قبل القراءة المجدولة (قرآن أو أذكار) تظهر رسالة أعلى الشاشة «سوف تبدأ قراءة سورة … بعد قليل» مع عدّاد، وتختفي مع بداية القراءة. وفي نهاية كل أذان أو قراءة مجدولة: «جارٍ العودة لآخر تطبيق مفتوح…».

## 1.9.9
- When the mosque page cannot be read, a red message stays at the top until it is read again (it was an amber "offline" pill): "the times could not be read from the mosque page — the adhan uses the mosque's saved times for today". It is shown even when the status setting is off; the green "أونلاين" comes back as soon as the page is read.
- The log records, for every adhan, how many ms after the mosque's time the sound started.
- إذا تعذّر جلب الأوقات من صفحة المسجد تبقى رسالة حمراء ثابتة أعلى الشاشة حتى تُقرأ الصفحة، ثم ترجع «● أونلاين» الخضراء. والسجل يكتب لكل أذان بعد كم ملّي ثانية من وقت المسجد بدأ الصوت.

## 1.9.8
- Fix: wrong adhan times. The desktop Mawaqit page (e.g. "byty") no longer has `confData` in its HTML (it is now an obfuscated `screen-payload`), so the app fell back to calculated Aladhan (Diyanet) times — e.g. Asr 14:22 instead of the mosque's 14:18. The payload is now decoded (the key is read from the page scripts if Mawaqit changes it).
- Times come ONLY from the mosque's own calendar for today's date. `confData.times` is no longer used: the /m/ pages are served from a cache that was 26 days old. The Aladhan fallback is removed. Offline, the last calendar of the same page is used; with none, there are no times and no adhan, and a red message says so.
- Tomorrow's alarms (auto-open before Fajr) use tomorrow's calendar entry.
- New status at the top: green dot "أونلاين" when the mosque page was read in the last 3 h, amber when the saved calendar is used. Setting under the cards ("times_badge", synced with Android).
- إصلاح: أوقات أذان خاطئة. صفحة Mawaqit (مثل «بيتي») صارت تخفي الأوقات بصيغة مشفّرة فكان التطبيق يأخذ أوقات Aladhan المحسوبة (العصر 14:22 بدل 14:18). صار يفك الصيغة الجديدة.
- الأوقات من تقويم المسجد نفسه لتاريخ اليوم فقط، لا مصدر بديل أبداً. بدون إنترنت: آخر تقويم محفوظ لنفس الصفحة؛ وإذا لا يوجد: لا أذان ورسالة حمراء «تعذّر جلب أوقات الصلاة الصحيحة».
- نقطة خضراء «أونلاين» بأعلى الشاشة عندما تُقرأ صفحة المسجد بنجاح.

## 1.9.7
- Fix: a long scheduled reading (al-Baqarah) froze after ~11 minutes. Every ayah already played stayed in the TV's memory (about 20 MB a minute) until the memory ran out; played ayahs are now let go.
- The reading can no longer hang: if the audio clock stops, or the next ayah does not arrive 6 s after the previous one ended, it starts again from there; a second time (or 15 s without the ayah) it goes on with the normal audio player. A decode that never answers is given up after 25 s, and an ayah that stops moving in the audio player for 25 s moves on to the next one.
- إصلاح: القراءة المجدولة الطويلة (البقرة) كانت تعلق بعد ~11 دقيقة؛ كل آية انقرأت كانت تبقى بذاكرة التلفاز (~20 ميغا بالدقيقة) لحد ما تخلص الذاكرة. صارت الآيات المقروءة تُحذف.
- القراءة ما عاد تعلق: إذا وقف الصوت أو ما وصلت الآية التالية خلال 6 ث، تعيد من مكانها؛ وإذا تكرر (أو 15 ث بلا آية) تكمل بالمشغّل العادي. وإذا وقفت آية بالمشغّل العادي 25 ث تنتقل للتالية.

## 1.9.6
- The app comes to the front only 10 seconds before the adhan (was 60), so a video keeps playing until then. New setting "app shows before the adhan by" (5-120 s) under "opening the app and going back".
- التطبيق يظهر قبل الأذان بـ 10 ثوانٍ فقط (كان 60)، فما يُشاهَد يستمر حتى ذلك الوقت. إعداد جديد «يظهر التطبيق قبل الأذان بـ» (5–120 ث).

## 1.9.5
- Fix: the spoken "the adhan of … is about to be called" was never played on the TV (only the chime): files inside the app answer with status 0, which was taken as an error. A clip that fails is tried again next time.
- Fix: the "today's times" and "auto-open test" tiles had no icon (the TV's fonts lack ◷ ◴). All tiles now use drawn (SVG) icons; the ⏸ sign in the Quran screen and the reading list is gone too.
- إصلاح: جملة «سيُرفع الآن أذان …» لم تكن تُسمع على التلفاز (كانت تُسمع النغمة فقط): ملفات التطبيق نفسه ترد بحالة 0 فكانت تُعتبر خطأ.
- إصلاح: أيقونتا «أوقات اليوم» و«تجربة الفتح التلقائي» لم تظهرا (خطوط التلفاز بلا ◷ ◴). كل أيقونات الشريط صارت مرسومة (SVG).

## 1.9.4
- Adhkar after the prayer: Ikhlas, Falaq, Nas and Ayat al-Kursi show their ayah numbers again, in gold, with the Quran's digits ﴿١﴾ ﴿٢﴾ ﴿٣﴾ (the empty ۝ marks are gone).
- أذكار ما بعد الصلاة: الإخلاص والفلق والناس وآية الكرسي رجعت فيها أرقام الآيات بالذهبي وبأرقام القرآن ﴿١﴾ ﴿٢﴾ ﴿٣﴾.

## 1.9.3
- The apps / actions strip (arrow key on the home screen) is now a column on the right instead of a row at the bottom that covered the prayer times; the home screen shrinks a little to its left. Up/Down move, OK opens, Back or Left closes. Setting "apps strip as a column on the right" (on by default; off = the old bottom row).
- شريط التطبيقات (السهم من الشاشة الرئيسية) صار عموداً طولياً على اليمين بدل الصف السفلي الذي كان يغطي أوقات الصلاة، والشاشة الرئيسية تصغر قليلاً لليسار. أعلى/أسفل للتنقل، OK للفتح، رجوع أو يسار للإغلاق. إعداد جديد في «الشكل».

## 1.9.2
- Settings open as a tall column on the right; the home screen shrinks into the space on its left, so the menu no longer covers the prayer times (setting "tall menu on the right", on by default; off = the old wide panel).
- Adhkar after the prayer: a round counter counts the repetitions down (33, 32, 31 … 1) over the page, and pauses with OK. Numbers on these pages use the digits 0-9.
- Ikhlas, Falaq and Nas are said 3 times after every prayer (new setting; off = 3 times after Fajr and Maghrib, once after the others).
- "Allahumma ajirni min an-nar" ×7 added after Fajr and Maghrib only (like the other Fajr / Maghrib adhkar).
- الإعدادات تفتح كعمود طولي على اليمين، والشاشة الرئيسية تصغر إلى يسارها فلا تتداخل مع أوقات الصلاة (إعداد «قائمة طولية على اليمين»، مفعّل افتراضياً).
- أذكار ما بعد الصلاة: عدّاد دائري يتناقص مع التكرار (33، 32، 31 … 1)، ويتوقف مع OK. الأرقام في هذه الصفحات 0-9.
- الإخلاص والمعوّذتان 3 مرات بعد كل صلاة (إعداد جديد؛ عند الإيقاف: 3 بعد الفجر والمغرب ومرة بعد غيرهما).
- «اللهم أجرني من النار» 7 مرات بعد الفجر والمغرب فقط.

## 1.9.1
- Settings: a title or value too long for its row now scrolls slowly on the selected row so the whole sentence can be read.
- Scheduled Quran readings no longer read the Bismillah twice. The default Ajamy folder (128 kbps) no longer exists on everyayah, so playback fell back to the 64 kbps one, whose ayah-1 files already start with the Bismillah. For that folder the separate Bismillah is skipped and shown as part of ayah 1; the dead folder is skipped at once. The Bismillah is also stripped from the ayah-1 text when the text starts with a hidden mark.
- Quran bar back as before: time left at its start (counting down), time reached on the moving marker, and at its end (counting up). The ayah / elapsed / left / surah-time line stays under it.
- Adhkar after the prayer in detail: one dhikr per page with how many times to repeat it (e.g. "3 times", "33 times") and its source; each page stays on long enough for the repetitions. 15 adhkar from the Sunnah (istighfar, tasbih 33/33/33, Ayat al-Kursi, the three Quls…); the Fajr/Maghrib-only ones only after those prayers.
- The "the adhan of … is about to be called" sentence is now spoken on the TV, like on Android (recorded clips, one per prayer and one for Jumuah). The banner shows at least 4 s so the sentence ends before the adhan. If a clip fails, the chime plays.
- الإعدادات: النص الطويل في السطر المختار يتحرك ببطء حتى تُقرأ الجملة كاملة.
- القراءة المجدولة لا تقرأ البسملة مرتين. مجلد العجمي 128 لم يعد موجوداً فكان التشغيل ينتقل لنسخة 64 التي فيها البسملة داخل الآية الأولى؛ صارت البسملة المنفصلة لا تُضاف لهذه النسخة.
- شريط تقدم القرآن رجع كما كان: الوقت ببدايته متناقص، الوقت على المؤشر، والوقت بنهايته متزايد.
- أذكار ما بعد الصلاة مفصّلة: كل ذكر بصفحة، مع عدد مرات التكرار ومصدره.
- جملة «سيُرفع الآن أذان …» صارت منطوقة على التلفاز مثل نسخة الجوال.

## 1.9.0
- Quran screen redesigned like the Android player: surah name on top, then reciter • Meccan/Medinan • number of ayahs (• from–to). The ayah being read is shown whole, wrapped over as many lines as it needs and as large as fits (it used to stay on one line and run off the screen), with its number ﴿٤﴾ in the text. Under it: "Ayah 4 of 200 • elapsed • left • surah time" (estimated from the letters of the ayahs not heard yet), a thin progress line, and "OK: pause / resume • Back: end the reading". No time per ayah any more. The home screen stays behind, darkened (new setting, default 88%).
- Pre-prayer bubble like the Android one: a round "Dhuhr / in / 04:59" badge in the last minutes before each adhan, now also over the prayer board (it was hidden there). Shape (circle / pill), size, seconds and position in the adhan settings. It is no longer hidden when the idle screen hides the cards.
- Adhan volume is now a real TV volume level (the number on the TV's own volume bar) instead of a percentage of the current volume: e.g. 11 for the prayers and 5 for Fajr. The TV is unmuted and set to that level with the "about to be called" banner, and put back as it was after the adhan (unless the volume was changed meanwhile). The old "minimum TV volume" is carried over.
- Each scheduled Quran reading has its own TV volume level (low at night, higher at noon), restored after the reading.
- The "about to be called" banner now has a soft two-tone chime (can be turned off); it ends before the adhan starts.
- The adhkar after the prayer are shown as text on the screen once the prayer is over (iqama + "show «prayer started» for"), one after the other, timed by their length; OK pauses, arrows go back/forward, Back ends. Works with or without the iqama countdown; per prayer.
- Numbers that tick inside Arabic text (ticker on the board, countdown card, iqama line, Quran line) are fixed-width left-to-right islands: they no longer jitter or swap digits.
- Fix: the scheduled-reading editor showed a row called "undefined".
- شاشة القرآن بتصميم جديد مثل نسخة الجوال: اسم السورة، ثم القارئ • مكية/مدنية • عدد الآيات. الآية المقروءة تظهر كاملة وتلتف على عدة أسطر بأكبر خط يتسع (كانت تبقى سطراً واحداً وتُقص)، ورقمها ﴿٤﴾ داخل النص. تحتها: «الآية 4 من 200 • مضى • بقي • زمن السورة» وخط تقدّم رفيع، ثم «OK: إيقاف مؤقت / متابعة • رجوع: إنهاء القراءة». لا وقت لكل آية. الخلفية الشاشة الرئيسية معتّمة (إعداد جديد، افتراضياً 88%).
- فقاعة ما قبل الصلاة مثل نسخة الجوال: دائرة «الظهر / بعد / 04:59» في آخر الدقائق قبل الأذان، وصارت تظهر فوق لوحة الأوقات أيضاً. الشكل والحجم والثواني والموضع في إعدادات الأذان.
- صوت الأذان صار رقماً حقيقياً من عدّاد صوت التلفاز بدل النسبة: مثلاً 11 للصلوات و5 للفجر. يُلغى الكتم ويُضبط الرقم مع رسالة «سيُرفع الأذان»، ويرجع الصوت كما كان بعد الأذان.
- لكل قراءة قرآن مجدولة رقم صوت خاص بها (منخفض ليلاً، أعلى ظهراً)، ويرجع الصوت بعدها.
- رسالة «سيُرفع الآن الأذان» صار معها نغمة تنبيه هادئة تنتهي قبل الأذان (يمكن إيقافها).
- أذكار ما بعد الصلاة تُعرض كتابةً بعد الإقامة وانتهاء الصلاة، ذكراً بعد ذكر حسب طوله، مع أو بدون عدّاد الإقامة.
- الأرقام المتحركة داخل النص العربي (الشريط، بطاقة العدّادات، الإقامة، سطر القرآن) صارت بعرض ثابت ولا تهتز.
- إصلاح: سطر «undefined» في محرر القراءة المجدولة.

## 1.8.1
- App icon wide (16:9, 490×276): the 2017 TV stretches the one app icon to a wide tile in the home bar, so the mosque now looks right there (in the apps list it looks a little narrow).
- أيقونة التطبيق عريضة (16:9): تلفاز 2017 يمطّ الأيقونة الواحدة إلى مربع عريض في شريط التطبيقات، فصار المسجد سليماً هناك (وفي قائمة التطبيقات يبدو أضيق قليلاً).

## 1.8.0
- Quran with no silence between ayahs (checked on the UE50MU6170): ayahs are decoded with Web Audio and each one is scheduled on the audio clock to start exactly where the previous one ends (minus "Join ayahs"). The next two ayahs are always downloaded ahead, and the reading waits for the second ayah before it starts, so a short Bismillah is not followed by a pause. New setting "Continuous recitation" (on by default, local to the TV); turned off, or if Web Audio fails, the reading uses the single player of 1.7.2.
- القرآن بلا سكوت بين الآيات (مُجرَّب على التلفاز): كل آية تُفك بـ Web Audio وتُجدول على ساعة الصوت لتبدأ بالضبط حيث تنتهي السابقة. آيتان قادمتان تُحمَّلان مسبقاً دائماً، والقراءة تنتظر الآية الثانية قبل البدء حتى لا يأتي سكوت بعد بسملة قصيرة. إعداد جديد «تلاوة متصلة بلا سكوت بين الآيات» (مفعّل افتراضياً، محلي للتلفاز)؛ عند إيقافه أو فشل Web Audio يرجع المشغّل الواحد كما في 1.7.2.

## 1.7.3
- App icon no longer stretched: the TV launcher shows the icon in a square tile, so the icon is square now (512×512) instead of 512×423. It appears after installing this version once with install-tv.ps1.
- أيقونة التطبيق لم تعد ممطوطة: شريط التطبيقات يعرضها في مربع، فصارت مربعة 512×512 بدل 512×423. تظهر بعد تثبيت هذا الإصدار مرة بـ install-tv.ps1.

## 1.7.2
- Fix (checked on the UE50MU6170 itself): the TV plays one <audio> at a time. Loading the next ayah into the second player paused the one that had just started, so the reading stayed on "loading" with no sound (1.7.0/1.7.1). The Quran and adhkar use one player again; the next ayah starts the moment the previous one ends, and "Join ayahs" still trims the end of each file.
- إصلاح (مُثبت على التلفاز نفسه): التلفاز يشغّل مشغّل صوت واحداً فقط. تحميل الآية التالية في مشغّل ثانٍ كان يوقف الأول فوراً، فبقيت القراءة على «جاري التحميل» بلا صوت. رجعنا لمشغّل واحد، والآية التالية تبدأ لحظة انتهاء السابقة، و«وصل الآيات» ما زال يقصّ آخر كل آية.

## 1.7.1
- Fix: Quran (scheduled and "listen now") stayed on "loading" with no sound on the TV. 1.7.0 played files from memory (blob: URLs), which the TV's media player does not play (it stays silent without an error). Files are played from their address again; the next ayah still waits preloaded in the second player, and the adhan is still loaded into the player 20 s ahead.
- إصلاح: القرآن (المجدول و«استمع الآن») كان يبقى على «جاري التحميل» بلا صوت على التلفاز، لأن مشغّل التلفاز لا يشغّل الملفات من الذاكرة. رجعنا للتشغيل من الرابط، مع بقاء الآية التالية جاهزة في المشغّل الثاني وتجهيز الأذان قبل 20 ث.

## 1.7.0
- The adhan starts on its exact second: the chosen sound is downloaded into memory in the 15 minutes before the prayer, loaded into the player 20 s ahead, and played at the second itself (before the screen work). Sounds from the library used to stream from GitHub and could take more than 6 s to start, after which the built-in Makkah adhan was played instead of the chosen one (Islam Sobhi). The test adhan works the same way.
- Quran without gaps between ayahs: two players take turns; the next ayah is downloaded and waits ready in the other player, and starts the moment the current one ends. "Join ayahs" (default 200 ms) cuts the silence at the end of each ayah file. Files are played from memory, so a slow server (Al-Ajami) no longer makes the sound stop and come back mid-surah. If a reciter's files do not load at all, the reading continues with Alafasy instead of stopping.
- Board: the word "بعد" is now on the right of the time left (RTL).
- New launcher icon to Samsung's Smart Hub spec: 512x423, full-bleed, no transparency (the old square 512x512 icon was stretched wide).
- Clearer settings: plain wording for the adhan, iqama, screen and night-dimming options, with a line under each one explaining it; the per-prayer adhan sounds moved into "Different sound for one prayer".
- الأذان يبدأ في ثانيته بالضبط: الصوت المختار يُحمَّل للذاكرة قبل الصلاة بربع ساعة ويُجهَّز في المشغّل قبل 20 ث. كان الصوت يُبث من GitHub وقد يتأخر أكثر من 6 ث فيُشغَّل أذان مكة المدمج بدل الصوت المختار (إسلام صبحي).
- القرآن بلا فواصل بين الآيات: مشغّلان يتناوبان، والآية التالية محمَّلة وجاهزة، وخيار «وصل الآيات» يحذف السكوت آخر كل آية. التشغيل من الذاكرة يمنع التقطّع مع العجمي، وإذا تعذّر صوت القارئ تكمل القراءة بصوت العفاسي.
- كلمة «بعد» صارت يمين العدّاد، وأيقونة جديدة بمقاس سامسونغ 512×423، ونصوص إعدادات أوضح.

## 1.6.0
- Phone remote and settings sync: the TV joins the same private GitHub repository as the Android app (`sync/settings.json`, `sync/cmds.json`). The web panel (moh-f.github.io/Mawaqit-Home/remote) can test an adhan, play a surah, stop, show a message, wake the screen and change a setting on the TV; commands arrive within about a minute.
- Pairing without typing on the remote: Settings > "Phone remote and sync" shows a QR code; the phone sends the repository and token encrypted (AES-256-GCM, key only in the QR code) through the dashboard relay.
- Only keys both apps read the same way are shared; TV-only things (sizes, positions, TV volume, Back key, favourite apps) never leave the TV. A "receive only" switch and a device name for targeted commands.
- التحكم من الجوال ومزامنة الإعدادات: التلفاز ينضم لنفس المستودع الخاص الذي يستعمله تطبيق Android. من صفحة التحكم: تجربة أذان، تشغيل سورة، إيقاف، رسالة على الشاشة، إيقاظ الشاشة، وتغيير أي إعداد، ويصل الأمر خلال دقيقة تقريباً.
- الربط بدون كتابة بالريموت: الإعدادات > «التحكم من الجوال والمزامنة» يعرض رمز QR، والجوال يرسل المستودع والمفتاح مشفّرين.
- تُزامَن فقط الإعدادات التي يفهمها التطبيقان بنفس المعنى؛ إعدادات التلفاز نفسه (الأحجام والمواقع والصوت وزر الرجوع) لا تخرج منه. خيار «يستقبل فقط» واسم للتلفاز لتوجيه الأوامر له.

## 1.5.0
- Colours that follow the prayer time: Fajr (rose dawn), Dhuhr (sunny), Maghrib (orange sunset), night (silver moonlight). The accent of names, cards and countdown changes with the sky. Settings > Look & fonts > Board colours: automatic, one fixed theme, or classic gold.
- Countdown ring next to the next prayer: a circle that shrinks until the adhan, with hours / minutes / seconds left in the middle (can be switched back to the bar).
- Nicer Arabic fonts: El Messiri for names and text, Cairo for the clock and times (also Reem Kufi, Amiri, or the original Tajawal), chosen separately.
- Smooth transitions: menus, adhan, iqama, Quran, the app strip and messages fade in and out (can be turned off).
- Ramadan mode (automatic from the Maghrib before the 1st of Ramadan until the last Maghrib): Imsak above the Fajr card, Iftar above the Maghrib card, a countdown to Iftar or Imsak in the ticker, and "time for iftar" on the Maghrib adhan. Imsak minutes from the mosque, or 10 min before Fajr (adjustable). "Always on" previews it.
- ألوان تتبع وقت الصلاة: فجر وردي، ظهر مشمس، مغرب برتقالي، ليل فضي. الإعدادات ← المظهر والخطوط ← ألوان اللوحة: تلقائي، أو ثيم ثابت، أو الذهبي الكلاسيكي.
- حلقة عدّ تنازلي بجانب الصلاة القادمة تتناقص حتى الأذان، وفي وسطها الوقت المتبقي (ويمكن الرجوع للشريط).
- خطوط عربية أجمل: المسيري للأسماء والنصوص، والقاهرة للساعة والأوقات (ومعها ريم كوفي وأميري وتجوّل الأصلي)، كل واحد يُختار لحاله.
- انتقالات ناعمة: القوائم والأذان والإقامة والقرآن وشريط التطبيقات والرسائل تظهر وتختفي بتدرّج (ويمكن إيقافها).
- وضع رمضان (تلقائي من مغرب آخر يوم في شعبان حتى مغرب آخر يوم في رمضان): الإمساك فوق بطاقة الفجر، الإفطار فوق بطاقة المغرب، عدّ للإفطار أو للإمساك في الشريط، و«حان وقت الإفطار» مع أذان المغرب. دقائق الإمساك من المسجد أو 10 د قبل الفجر (قابلة للتعديل). «ظاهر دائماً» للمعاينة.

## 1.4.0
- Fixed-width digits everywhere a number ticks (board clock and seconds, next-prayer countdown, countdown card, pre-adhan badge, iqama, player): nothing shifts any more.
- Quran / adhkar player: 00:00 at the start of the bar, the length of the whole reading at its end (≈ until every ayah length is known), and the time reached above the moving marker.
- Board: sunrise to the right of the clock and Jumuah to its left, a little lower (setting «الشروق والجمعة بجانب الساعة»; off = the old places).
- Optional photo background on the board that changes every N minutes: Wikimedia Commons featured landscapes or mosques, Bing picture of the day, or your own links; adjustable darkening; credit shown small.
- أرقام بعرض ثابت في كل مكان تتحرك فيه الثواني، فلا يهتز شيء.
- مشغّل القرآن والأذكار: 00:00 ببداية الشريط، والمدة الكاملة بنهايته، والوقت الحالي فوق المؤشر المتحرك.
- لوحة الأوقات: الشروق يمين الساعة والجمعة يسارها، تحتها بقليل (خيار في الإعدادات).
- خلفية صور اختيارية تتبدّل كل مدة: طبيعة أو مساجد من Wikimedia، صورة Bing اليومية، أو روابطك، مع تعتيم قابل للضبط.

## 1.3.1
- The adhan never waits for the network: when the TV is offline (or the chosen sound has not started after 6 s) it plays the built-in adhan / du'a shipped inside the app. Fajr gets the built-in fajr adhan.
- The network recovers by itself after the TV wakes from standby (checked every 10 s, the "online" event is not always delivered); the "no internet" notice is not shown over the adhan.
- الأذان لا ينتظر الإنترنت أبداً: إذا كان التلفاز بدون اتصال (أو لم يبدأ الصوت المختار خلال 6 ث) يُشغَّل الأذان/الدعاء المدمج داخل التطبيق، وللفجر أذان الفجر المدمج.
- الاتصال يعود تلقائياً بعد استيقاظ التلفاز (فحص كل 10 ث)، ولا تظهر رسالة «لا يوجد اتصال» فوق الأذان.

## 1.3.0
- Settings redesigned: grouped sections, icons, a one-line summary under each entry, on/off switches, a breadcrumb, key hints, a scroll bar.
- Scheduled Quran at a fixed hour: the time can now be set and saved (new time picker: left/right or type 2130 for 21:30). Unsaved edits are dropped by "back without saving".
- Reciter Ahmed al-Ajamy plays again (correct everyayah folder; a reading that stays silent for 12 s moves on to the next source).
- New "TV & remote" section: Back keeps the app on screen (it stays the TV's last app); TV volume and mute; optional minimum TV volume for the adhan, restored afterwards. Volume and mute keys always reach the TV, also inside menus.
- إعادة تصميم الإعدادات: أقسام واضحة وأيقونات وسطر ملخّص تحت كل خيار ومفاتيح تشغيل/إيقاف ومسار القائمة وتلميحات الأزرار.
- القراءة المجدولة بساعة محددة: أصبح ضبط الوقت وحفظه يعمل (منتقي وقت جديد: يمين/يسار أو اكتب 2130 لـ 21:30).
- القارئ أحمد العجمي يعمل من جديد.
- قسم جديد «التلفاز والريموت»: زر الرجوع لا يغلق التطبيق فيبقى «آخر تطبيق»، صوت التلفاز والكتم، وحد أدنى لصوت التلفاز وقت الأذان يعود بعده كما كان. أزرار الصوت تعمل دائماً حتى داخل القوائم.

## 1.2.0
- Current device: a small, quiet label at the top centre with the TV's make and model (Samsung does not let apps read the TV's own name). On by default; Settings > Page and display > "Device name at the top" hides it. It fades with the icons when the screen saver starts.
- الجهاز الحالي: شارة صغيرة هادئة بأعلى منتصف الشاشة فيها نوع التلفاز وموديله (سامسونغ لا تسمح للتطبيقات بقراءة اسم التلفاز). مفعّلة افتراضياً، وتُخفى من الإعدادات > الصفحة والعرض > «اسم الجهاز بأعلى الشاشة». تختفي مع الأيقونات عند بدء حافظ الشاشة.

## 1.1.0
- New main screen: the prayer board is the default (mawaqit.net refuses to be shown inside apps). A sky that changes with the prayer time (dawn, morning, day, golden afternoon, sunset, night with stars), slow moving light, a subtle Islamic pattern, a big clock, Gregorian and Hijri date with the real moon, the next prayer with a live countdown and progress bar, six prayer cards with iqama times, and a ticker for Ramadan, Eid and occasions.
- "Auto-open test": a test adhan 2 minutes later that the TV alarm must bring to the front.
- The favourite-apps tile is gone (Samsung does not let apps read the app list).
- شاشة رئيسية جديدة: لوحة الأوقات هي الافتراضية (موقع Mawaqit يمنع عرض صفحته داخل التطبيقات). سماء تتغيّر مع وقت الصلاة ونجوم في الليل، ساعة كبيرة، التاريخ الميلادي والهجري مع القمر، الصلاة القادمة بعدّ تنازلي وشريط تقدّم، ست بطاقات للصلوات مع الإقامة، وشريط متحرك للعدّادات والمناسبات.
- «تجربة الفتح التلقائي»: أذان تجريبي بعد دقيقتين يفتحه منبّه التلفزيون.
- إزالة زر التطبيقات المفضلة (سامسونغ لا تسمح بقراءة قائمة التطبيقات).

## 1.0.0
- First Samsung Smart TV (Tizen 3.0+) version: live Mawaqit page, adhan with du'a, iqama, adhkar, Quran, weather, moon, countdowns, screen saver stages.
- أول إصدار لتلفزيونات سامسونغ (Tizen 3.0 وأحدث): صفحة مواقيت المباشرة، الأذان والدعاء، الإقامة، الأذكار، القرآن، الطقس، القمر، العدّادات، مراحل حافظ الشاشة.
