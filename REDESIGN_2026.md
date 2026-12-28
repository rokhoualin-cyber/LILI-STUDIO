# LILI-STUDIO — « Aurora Glass » (2026-12)

## الهوية البصرية
- **المفهوم:** زجاج قطبي وشفق أخضر/سماوي/ليموني — هاوية خضراء `#04120F`، عمق `#071C18`، تيل `#0C2A25`، سماوي قطبي `#38D9E8`، نعناع جليدي `#9FF3E4`، ليمون `#F3E27A`، لؤلؤ `#F4FBF8`.
- **الشعار الأصلي «Prism-L Aurora Ribbon»:** حرف L مجسّم من ألواح زجاجية مطوية (عمود بلّوري + قدم متدرجة سماوي→نعناع→ليمون) يعبر خلفه شريط شفق، مع جوهرة ليمونية معلّقة ونجوم/نقاط ضوء. أصول: `design/lili-studio/logo.svg`، `logo-round.svg`، `logo-foreground.svg`، `logo.png`، `logo.webp` (512)، ونُسخ 1024 داخل `res/drawable/img_lili8k_brand_logo_1798202993242.webp` و`img_launcher_emblem.png` و`lili8k_icon_emblem_1798202990269.png` (أمامية شفافة).
- **الخلفيات (WebP جديدة كلياً):**
  - `res/drawable/img_lili8k_splash_art_1798202991357.webp` (1080×1920): ستارة شفق علوية، ألواح زجاجية عائمة، قمر ليموني، وهج أفقي.
  - `res/drawable/img_lili8k_hero_cinema_1798202994005.webp` (1600×900): لافتة/هيرو «LILI STUDIO — AURORA GLASS · 8K STREAMING» بأعمدة زجاجية وقمر ليموني (وهي أيضاً `android:banner` في البيان).
  - 12 مشهد `bg3d_*.webp` (1600×900) بأسلوب Aurora Glass: سينما، بث مباشر، رياضة، مسلسلات، أطفال، وثائقي، إسلامي، موسيقى، رمضان، مكتبة، ألعاب، أخبار — بأحجام أصغر بكثير من الأصل (≈16–30KB لكل مشهد بدل 116–238KB).
- **أيقونات النظام:** `mipmap-mdpi → xxxhdpi` (legacy + round) جديدة، `ic_launcher_foreground.xml` + `ic_launcher_background.xml` (تدرّج هاوية→تيل) و`values/colors.xml` محدّثة.

## ما تم تغييره
- `ui/theme/Color.kt`: إعادة تعيين كل قيم الألوان مع **الحفاظ على أسماء الرموز** التي تعتمد عليها الاختبارات (`MidnightSapphire`, `DeepNavy`, `ChampagneGold`, `SapphireAccent`, `LuminousBlue`, `SoftGold`, `BurnishedGold`, `GoldBorderSubtle`, `GoldGlow`, `SoftBlueFocus*`, `PureIvory`, `SilverMist`, `SlateMuted`, `Surface*`, `ScrimDark`, `Phone*`). لوحة التلفاز أصبحت هاوية/تيل مع ليمون وسماوي قطبي، وبريستات الهاتف الثلاثة أعيد تنسيقها ضمن عائلة Aurora Glass (افتراضي «Lagon Polaire & Citron»، «Glacier Night & Platinum»، «Crimson Velvet & Warm Bronze»).
- `ui/theme/Theme.kt`: تحديث الألوان الحرفية الداخلية (34D399/14B8A6/A7F3D0/CBD5E1) إلى لوحة Aurora Glass، مع الإبقاء على `TvPalette`, `phonePaletteFor`, `Lili8kTheme`, `LiliDeviceType`, `PhoneColorPreset`, `PhoneBackdropStyle` وكل التوقيعات كما هي.
- `ui/components/Lili8kLogo.kt`: الشعار النصي LILI8K مع الشعار الجديد، خلفية الإطار `#04120F`، وشريط «ULTRA» بألوان الهوية، وتغيير السطر التعريفي إلى «AURORA GLASS • CINÉMA PRIVÉ».
- `ui/Lili8kApp.kt` (خلفية `#04120F`)، `data/preferences/UserPreferencesRepository.kt` (لون السماء المفضلة `#38D9E8`)، `data/smart/SmartLauncherModels.kt` (لون `#F3E27A`).
- لم تُحذف أي خلفية أو شاشة أو مورد؛ عدد مشاهد `LiliBackdrops` بقي 72 (12 pack3dWebp + 60 صورة) كما تتحقق منه الاختبارات، و`CinematicBackdropLayer` و`LuxuryScreensaverAndIntro` تستخدمان الأصول واللوحة الجديدة تلقائياً.

## الوظائف المحفوظة
- لا تغيير في منطق IPTV (Xtream / M3U / Stalker)، المشغّل، التخزين المحلي (Room/DataStore)، الاشتراكات والأكواد/QR، الذكاء الاصطناعي (`LiliAiRepository`)، المزامنة، الإعدادات، القسم الإسلامي، الواجهات العربية/الفرنسية، `applicationId`، التوقيع، أو أي اختبار.
- أسماء الرموز والأصناف والوسوم (`testTag`) كما هي؛ التعديل بصري فقط.

## التحقق
- **اختبارات الوحدة (25 اختباراً في المستودع) + بناء APK:** عبر GitHub Actions (`.github/workflows/android-validation.yml`: `testDebugUnitTest assembleDebug`) على فرع `redesign/premium-2026-12` ثم `main`؛ النتيجة في التقرير النهائي. لا يمكن تشغيل Gradle محلياً (ذاكرة 7.9GB).
- **محلياً:** التحقق من توليد الأصول وصحتها البصرية عبر `design/lili-studio/preview.png` (شعار، دائري، لافتة 1600×900، شاشة انطلاق 1080×1920، 5 مشاهد من 12).
- **جهاز حقيقي:** لم يُختبر على تلفاز/هاتف فعلي بعد؛ لقطات الشاشة الحقيقية غير متاحة محلياً بدون محاكي. لقطات الهوية/الأصول في `redesign-2026/screenshots/LILI-STUDIO/`.

## ملاحظات
- تغيّر امتداد الأصول المقابلة لـ `img_lili8k_*` من JPG/PNG إلى WebP بنفس أسماء الموارد، لذا تبقى كل مراجع `R.drawable.*` والبيان صالحة.
