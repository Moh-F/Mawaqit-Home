# Mawaqit Home for Samsung TV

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
