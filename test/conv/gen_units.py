# Generates assets/conv/units.json (data-driven unit catalogue). Run: python3 gen_units.py
import json, math, os
PI = math.pi
cats = []
def cat(id, fa, en, base, icon, units, note=None):
    c = {"id": id, "fa": fa, "en": en, "base": base, "icon": icon, "units": []}
    if note: c["note"] = note
    for u in units:
        uid, fa_, en_, sym, f = u[:5]
        d = {"id": uid, "fa": fa_, "en": en_, "sym": sym}
        extra = u[5] if len(u) > 5 else {}
        if isinstance(f, str): d["fn"] = f
        elif f is not None: d["f"] = f
        d.update(extra)
        c["units"].append(d)
    cats.append(c)
T = {"trad": True}
# ---------------- length (m)
cat("length", "طول", "Length", "m", "ruler", [
 ("pm","پیکومتر","Picometre","pm",1e-12), ("angstrom","آنگستروم","Ångström","Å",1e-10),
 ("nm","نانومتر","Nanometre","nm",1e-9), ("um","میکرومتر","Micrometre","µm",1e-6),
 ("mm","میلی‌متر","Millimetre","mm",1e-3), ("cm","سانتی‌متر","Centimetre","cm",1e-2),
 ("dm","دسی‌متر","Decimetre","dm",0.1), ("m","متر","Metre","m",1),
 ("km","کیلومتر","Kilometre","km",1000),
 ("thou","هزارم اینچ","Thou (mil)","thou",2.54e-5), ("in","اینچ","Inch","in",0.0254),
 ("hand","هند","Hand","hh",0.1016), ("ft","فوت","Foot","ft",0.3048), ("yd","یارد","Yard","yd",0.9144),
 ("fathom","فاتوم (قلاج)","Fathom","ftm",1.8288), ("chain","زنجیر","Chain","ch",20.1168),
 ("furlong","فرلانگ","Furlong","fur",201.168), ("mi","مایل","Mile","mi",1609.344),
 ("league","لیگ","League","lea",4828.032), ("nmi","مایل دریایی","Nautical mile","NM",1852),
 ("au","واحد نجومی","Astronomical unit","au",149597870700),
 ("ly","سال نوری","Light-year","ly",9460730472580800),
 ("pc","پارسک","Parsec","pc",3.0856775814913673e16),
 ("re","شعاع زمین","Earth radius","R⊕",6371008.8),
 # traditional Iranian (modern customary values; see API.md)
 ("ir_bahr","بهر","Bahr","بهر",0.0325,T), ("ir_bandangosht","بند انگشت","Finger joint","بند",0.02,T),
 ("ir_gereh","گره","Gereh","گره",0.065,T), ("ir_vajab","وجب","Vajab (span)","وجب",0.225,T),
 ("ir_charak","چارک (طول)","Charak (¼ zar)","چارک",0.26,T), ("ir_arash","ارش","Arash","ارش",0.52,T),
 ("ir_zar","ذرع (گز)","Zar / Gaz","ذرع",1.04,T), ("ir_gam","گام","Gam (pace)","گام",0.75,T),
 ("ir_mil","میل","Mil (⅓ farsang)","میل",2000,T),
 ("ir_farsang","فرسنگ (فرسخ)","Farsang (parasang)","فرسنگ",6000,T),
 ("ir_farsang_old","فرسنگ قدیم (۶۰۰۰ ذرع)","Farsang (6000 zar)","فرسنگ ق",6240,T),
])
# ---------------- area (m2)
cat("area", "مساحت", "Area", "m2", "area", [
 ("mm2","میلی‌متر مربع","Square millimetre","mm²",1e-6), ("cm2","سانتی‌متر مربع","Square centimetre","cm²",1e-4),
 ("dm2","دسی‌متر مربع","Square decimetre","dm²",1e-2), ("m2","متر مربع","Square metre","m²",1),
 ("are","آر","Are","a",100), ("ha","هکتار","Hectare","ha",1e4), ("km2","کیلومتر مربع","Square kilometre","km²",1e6),
 ("in2","اینچ مربع","Square inch","in²",0.00064516), ("ft2","فوت مربع","Square foot","ft²",0.09290304),
 ("yd2","یارد مربع","Square yard","yd²",0.83612736), ("acre","ایکر (جریب فرنگی)","Acre","ac",4046.8564224),
 ("mi2","مایل مربع","Square mile","mi²",2589988.110336),
 ("ir_zar2","ذرع مربع","Square zar","ذرع²",1.0816,T),
 ("ir_jarib","جریب","Jarib (Iran, = 1 ha)","جریب",10000,T),
 ("ir_qasab","قصب","Qasab","قصب",14.4,T),
])
# ---------------- volume (m3)
cat("volume", "حجم", "Volume", "m3", "beaker", [
 ("mm3","میلی‌متر مکعب","Cubic millimetre","mm³",1e-9), ("ml","میلی‌لیتر (سی‌سی)","Millilitre (cc)","mL",1e-6),
 ("cl","سانتی‌لیتر","Centilitre","cL",1e-5), ("dl","دسی‌لیتر","Decilitre","dL",1e-4),
 ("l","لیتر","Litre","L",1e-3), ("m3","متر مکعب","Cubic metre","m³",1), ("km3","کیلومتر مکعب","Cubic kilometre","km³",1e9),
 ("tsp_us","قاشق چای‌خوری (آمریکا)","US teaspoon","tsp",4.92892159375e-6),
 ("tbsp_us","قاشق غذاخوری (آمریکا)","US tablespoon","tbsp",1.478676478125e-5),
 ("floz_us","اونس مایع (آمریکا)","US fluid ounce","fl oz",2.95735295625e-5),
 ("cup_us","پیمانه (آمریکا)","US cup","cup",2.365882365e-4),
 ("pt_us","پاینت (آمریکا)","US pint","pt",4.73176473e-4), ("qt_us","کوارت (آمریکا)","US quart","qt",9.46352946e-4),
 ("gal_us","گالن (آمریکا)","US gallon","gal",3.785411784e-3),
 ("floz_uk","اونس مایع (بریتانیا)","Imperial fluid ounce","fl oz UK",2.84130625e-5),
 ("pt_uk","پاینت (بریتانیا)","Imperial pint","pt UK",5.6826125e-4),
 ("qt_uk","کوارت (بریتانیا)","Imperial quart","qt UK",1.1365225e-3),
 ("gal_uk","گالن (بریتانیا)","Imperial gallon","gal UK",4.54609e-3),
 ("tsp_m","قاشق چای‌خوری (متریک)","Metric teaspoon","tsp m",5e-6),
 ("tbsp_m","قاشق غذاخوری (متریک)","Metric tablespoon","tbsp m",1.5e-5),
 ("cup_m","پیمانه (متریک)","Metric cup","cup m",2.5e-4),
 ("in3","اینچ مکعب","Cubic inch","in³",1.6387064e-5), ("ft3","فوت مکعب","Cubic foot","ft³",0.028316846592),
 ("yd3","یارد مکعب","Cubic yard","yd³",0.764554857984),
 ("bbl","بشکه نفت","Oil barrel","bbl",0.158987294928),
 ("acft","ایکر-فوت","Acre-foot","ac·ft",1233.48183754752),
])
# ---------------- mass (kg)
cat("mass", "جرم و وزن", "Mass / Weight", "kg", "scale", [
 ("da","دالتون","Dalton (u)","Da",1.66053906660e-27),
 ("ug","میکروگرم","Microgram","µg",1e-9), ("mg","میلی‌گرم","Milligram","mg",1e-6),
 ("ct","قیراط (جواهر)","Carat","ct",2e-4), ("g","گرم","Gram","g",1e-3), ("kg","کیلوگرم","Kilogram","kg",1),
 ("q","کوینتال","Quintal","q",100), ("t","تن","Tonne","t",1000),
 ("gr","گرین","Grain","gr",6.479891e-5), ("dr","درم (آوردوپوا)","Dram","dr",1.7718451953125e-3),
 ("oz","اونس","Ounce","oz",0.028349523125), ("ozt","اونس تروا","Troy ounce","oz t",0.0311034768),
 ("lb","پوند","Pound","lb",0.45359237), ("lbt","پوند تروا","Troy pound","lb t",0.3732417216),
 ("st","استون","Stone","st",6.35029318), ("ton_us","تن کوتاه (آمریکا)","Short ton","sh tn",907.18474),
 ("ton_uk","تن بلند (بریتانیا)","Long ton","LT",1016.0469088),
 ("ir_gandom","گندم","Gandom (¼ nokhod)","گندم",4.8e-5,T), ("ir_jo","جو","Jo (⅓ nokhod)","جو",6.4e-5,T),
 ("ir_nokhod","نخود","Nokhod","نخود",1.92e-4,T), ("ir_dang","دانگ","Dang (⅙ mesghal)","دانگ",7.68e-4,T),
 ("ir_mesghal_shari","مثقال شرعی","Mesghal (shar'i, 18 nokhod)","مثقال ش",3.456e-3,T),
 ("ir_mesghal","مثقال (صیرفی)","Mesghal (sayrafi, 24 nokhod)","مثقال",4.608e-3,T),
 ("ir_mesghal_moamoli","مثقال معمولی (¹⁄₁₆ سیر)","Mesghal (common, 1/16 sir)","مثقال م",4.6875e-3,T),
 ("ir_sir","سیر","Sir","سیر",0.075,T), ("ir_charak","چارک","Charak (¼ man)","چارک",0.75,T),
 ("ir_man","من تبریز","Man (Tabriz)","من",3,T), ("ir_man_shah","من شاه (اصفهان)","Man-e Shah","من شاه",6,T),
 ("ir_man_rey","من ری","Man-e Rey","ری",12,T), ("ir_put","پوت","Put (pood)","پوت",16.38,T),
 ("ir_kharvar","خروار","Kharvar (100 man)","خروار",300,T),
])
# ---------------- temperature (K) : K = x*f + o
cat("temperature", "دما", "Temperature", "K", "thermometer", [
 ("c","سلسیوس","Celsius","°C",1,{"o":273.15}), ("f","فارنهایت","Fahrenheit","°F",5/9,{"o":273.15-32*5/9}),
 ("k","کلوین","Kelvin","K",1), ("r","رانکین","Rankine","°R",5/9),
 ("re","رئومور","Réaumur","°Ré",1.25,{"o":273.15}), ("de","دلیسل","Delisle","°De",-2/3,{"o":373.15}),
 ("n","نیوتن","Newton","°N",100/33,{"o":273.15}), ("ro","رومر","Rømer","°Rø",40/21,{"o":273.15-7.5*40/21}),
])
# ---------------- speed (m/s)
cat("speed", "سرعت", "Speed", "m/s", "speed", [
 ("mms","میلی‌متر بر ثانیه","Millimetre/second","mm/s",1e-3), ("cms","سانتی‌متر بر ثانیه","Centimetre/second","cm/s",1e-2),
 ("ms","متر بر ثانیه","Metre/second","m/s",1), ("kmh","کیلومتر بر ساعت","Kilometre/hour","km/h",1/3.6),
 ("kms","کیلومتر بر ثانیه","Kilometre/second","km/s",1000), ("ins","اینچ بر ثانیه","Inch/second","in/s",0.0254),
 ("fts","فوت بر ثانیه","Foot/second","ft/s",0.3048), ("mph","مایل بر ساعت","Mile/hour","mph",0.44704),
 ("kn","گره دریایی","Knot","kn",1852/3600), ("mach","ماخ (سطح دریا)","Mach (ISA sea level)","M",340.294),
 ("c","سرعت نور","Speed of light","c",299792458),
])
cat("acceleration", "شتاب", "Acceleration", "m/s2", "rocket", [
 ("ms2","متر بر مجذور ثانیه","Metre/second²","m/s²",1), ("cms2","سانتی‌متر بر مجذور ثانیه","Centimetre/second²","cm/s²",0.01),
 ("gal","گال","Gal","Gal",0.01), ("fts2","فوت بر مجذور ثانیه","Foot/second²","ft/s²",0.3048),
 ("g0","شتاب گرانش (g)","Standard gravity","g",9.80665), ("kmhs","کیلومتر بر ساعت بر ثانیه","km/h per second","km/h/s",1/3.6),
])
D = 86400
cat("time", "زمان", "Time", "s", "clock", [
 ("ns","نانوثانیه","Nanosecond","ns",1e-9), ("us","میکروثانیه","Microsecond","µs",1e-6),
 ("ms","میلی‌ثانیه","Millisecond","ms",1e-3), ("s","ثانیه","Second","s",1), ("min","دقیقه","Minute","min",60),
 ("h","ساعت","Hour","h",3600), ("d","روز","Day","d",D), ("sidd","روز نجومی","Sidereal day","sd",86164.0905),
 ("wk","هفته","Week","wk",7*D), ("fortnight","دو هفته","Fortnight","fn",14*D),
 ("synmo","ماه قمری (هلالی)","Synodic month","syn mo",29.530588853*D),
 ("mo","ماه (میانگین گریگوری)","Month (avg Gregorian)","mo",30.436875*D),
 ("yr","سال (گریگوری)","Year (Gregorian)","yr",365.2425*D), ("yr_j","سال ژولینی","Julian year","a",365.25*D),
 ("yr_trop","سال خورشیدی (حقیقی)","Tropical year","yr t",365.24219*D),
 ("yr_lunar","سال قمری","Lunar year (12 synodic months)","yr q",12*29.530588853*D),
 ("decade","دهه","Decade","dec",3652.425*D), ("century","سده (قرن)","Century","c",36524.25*D),
 ("millennium","هزاره","Millennium","ka",365242.5*D),
])
cat("pressure", "فشار", "Pressure", "Pa", "gauge", [
 ("pa","پاسکال","Pascal","Pa",1), ("hpa","هکتوپاسکال","Hectopascal","hPa",100), ("kpa","کیلوپاسکال","Kilopascal","kPa",1000),
 ("mpa","مگاپاسکال","Megapascal","MPa",1e6), ("mbar","میلی‌بار","Millibar","mbar",100), ("bar","بار","Bar","bar",1e5),
 ("atm","اتمسفر","Atmosphere","atm",101325), ("at","اتمسفر فنی (kgf/cm²)","Technical atmosphere","at",98066.5),
 ("psi","پوند بر اینچ مربع","PSI","psi",6894.757293168361), ("ksi","کیلو پوند بر اینچ مربع","KSI","ksi",6894757.293168361),
 ("mmhg","میلی‌متر جیوه","mmHg","mmHg",133.322387415), ("torr","تور","Torr","Torr",101325/760),
 ("inhg","اینچ جیوه","inHg","inHg",3386.389), ("cmh2o","سانتی‌متر آب","cmH₂O","cmH₂O",98.0665),
 ("inh2o","اینچ آب","inH₂O","inH₂O",249.08891),
])
cat("energy", "انرژی", "Energy", "J", "bolt", [
 ("ev","الکترون‌ولت","Electronvolt","eV",1.602176634e-19), ("erg","ارگ","Erg","erg",1e-7), ("j","ژول","Joule","J",1),
 ("kj","کیلوژول","Kilojoule","kJ",1e3), ("mj","مگاژول","Megajoule","MJ",1e6), ("gj","گیگاژول","Gigajoule","GJ",1e9),
 ("cal","کالری","Calorie (thermochemical)","cal",4.184), ("kcal","کیلوکالری","Kilocalorie","kcal",4184),
 ("wh","وات‌ساعت","Watt-hour","Wh",3600), ("kwh","کیلووات‌ساعت","Kilowatt-hour","kWh",3.6e6),
 ("mwh","مگاوات‌ساعت","Megawatt-hour","MWh",3.6e9), ("btu","بی‌تی‌یو","BTU (IT)","BTU",1055.05585262),
 ("therm","ترم","Therm (EC)","thm",105505585.262), ("ftlbf","فوت-پوند","Foot-pound force","ft·lbf",1.3558179483314004),
 ("ttnt","تن تی‌ان‌تی","Ton of TNT","tTNT",4.184e9), ("toe","تن معادل نفت","Tonne of oil equivalent","toe",4.1868e10),
])
cat("power", "توان", "Power", "W", "power", [
 ("mw","میلی‌وات","Milliwatt","mW",1e-3), ("w","وات","Watt","W",1), ("kw","کیلووات","Kilowatt","kW",1e3),
 ("megaw","مگاوات","Megawatt","MW",1e6), ("gw","گیگاوات","Gigawatt","GW",1e9),
 ("hp","اسب بخار (مکانیکی)","Horsepower (mechanical)","hp",745.69987158227022),
 ("ps","اسب بخار (متریک)","Metric horsepower","PS",735.49875),
 ("btuh","بی‌تی‌یو بر ساعت","BTU/hour","BTU/h",0.29307107017), ("kcalh","کیلوکالری بر ساعت","kcal/hour","kcal/h",4184/3600),
 ("ftlbfs","فوت-پوند بر ثانیه","ft·lbf/s","ft·lbf/s",1.3558179483314004),
 ("tr","تن تبرید","Ton of refrigeration","TR",3516.8528420667),
 ("dbm","دسی‌بل میلی‌وات","dBm","dBm","dbm"), ("dbw","دسی‌بل وات","dBW","dBW","dbw"),
])
cat("force", "نیرو", "Force", "N", "force", [
 ("dyn","داین","Dyne","dyn",1e-5), ("mn","میلی‌نیوتن","Millinewton","mN",1e-3), ("n","نیوتن","Newton","N",1),
 ("kn","کیلونیوتن","Kilonewton","kN",1e3), ("kgf","کیلوگرم-نیرو","Kilogram-force","kgf",9.80665),
 ("tf","تن-نیرو","Tonne-force","tf",9806.65), ("lbf","پوند-نیرو","Pound-force","lbf",4.4482216152605),
 ("pdl","پوندال","Poundal","pdl",0.138254954376), ("kip","کیپ","Kip","kip",4448.2216152605),
])
cat("torque", "گشتاور", "Torque", "N·m", "wrench", [
 ("nm","نیوتن‌متر","Newton-metre","N·m",1), ("knm","کیلونیوتن‌متر","Kilonewton-metre","kN·m",1e3),
 ("ncm","نیوتن‌سانتی‌متر","Newton-centimetre","N·cm",0.01), ("dyncm","داین‌سانتی‌متر","Dyne-centimetre","dyn·cm",1e-7),
 ("kgfm","کیلوگرم‌نیرو-متر","Kilogram-force metre","kgf·m",9.80665),
 ("lbfft","پوند-فوت","Pound-foot","lbf·ft",1.3558179483314004), ("lbfin","پوند-اینچ","Pound-inch","lbf·in",0.1129848290276167),
 ("ozfin","اونس-اینچ","Ounce-inch","ozf·in",0.00706155181422604),
])
cat("frequency", "بسامد (فرکانس)", "Frequency", "Hz", "wave", [
 ("hz","هرتز","Hertz","Hz",1), ("khz","کیلوهرتز","Kilohertz","kHz",1e3), ("mhz","مگاهرتز","Megahertz","MHz",1e6),
 ("ghz","گیگاهرتز","Gigahertz","GHz",1e9), ("thz","تراهرتز","Terahertz","THz",1e12),
 ("rpm","دور بر دقیقه","Revolutions/minute","rpm",1/60), ("bpm","ضربه بر دقیقه","Beats/minute","bpm",1/60),
 ("rads","رادیان بر ثانیه","Radian/second","rad/s",1/(2*PI)), ("degs","درجه بر ثانیه","Degree/second","°/s",1/360),
])
cat("angle", "زاویه", "Angle", "rad", "angle", [
 ("mas","میلی‌ثانیه قوسی","Milliarcsecond","mas",PI/648000000), ("arcsec","ثانیه قوسی","Arcsecond","″",PI/648000),
 ("arcmin","دقیقه قوسی","Arcminute","′",PI/10800), ("deg","درجه","Degree","°",PI/180),
 ("grad","گراد","Gradian","gon",PI/200), ("rad","رادیان","Radian","rad",1), ("mrad","میلی‌رادیان","Milliradian","mrad",1e-3),
 ("mil","میل ناتو","NATO mil","mil",2*PI/6400), ("hourang","ساعت زاویه‌ای","Hour angle","h",PI/12),
 ("sign","برج (۳۰ درجه)","Zodiac sign (30°)","برج",PI/6), ("quad","ربع دایره","Quadrant","quad",PI/2),
 ("turn","دور کامل","Turn","tr",2*PI),
])
B = 8
cat("data", "حجم داده", "Data storage", "bit", "storage", [
 ("bit","بیت","Bit","b",1), ("nibble","نیبل","Nibble","nibble",4), ("byte","بایت","Byte","B",8),
 ("kbit","کیلوبیت","Kilobit","kb",1e3), ("mbit","مگابیت","Megabit","Mb",1e6), ("gbit","گیگابیت","Gigabit","Gb",1e9),
 ("tbit","ترابیت","Terabit","Tb",1e12),
 ("kb","کیلوبایت","Kilobyte","kB",B*1e3), ("mb","مگابایت","Megabyte","MB",B*1e6), ("gb","گیگابایت","Gigabyte","GB",B*1e9),
 ("tb","ترابایت","Terabyte","TB",B*1e12), ("pb","پتابایت","Petabyte","PB",B*1e15), ("eb","اگزابایت","Exabyte","EB",B*1e18),
 ("kib","کیبی‌بایت","Kibibyte","KiB",B*2**10), ("mib","مبی‌بایت","Mebibyte","MiB",B*2**20), ("gib","گیبی‌بایت","Gibibyte","GiB",B*2**30),
 ("tib","تبی‌بایت","Tebibyte","TiB",B*2**40), ("pib","پبی‌بایت","Pebibyte","PiB",B*2**50), ("eib","اگزبی‌بایت","Exbibyte","EiB",B*2**60),
])
cat("datarate", "سرعت انتقال داده", "Data rate", "bit/s", "wifi", [
 ("bps","بیت بر ثانیه","Bit/second","bps",1), ("kbps","کیلوبیت بر ثانیه","Kilobit/second","kbps",1e3),
 ("mbps","مگابیت بر ثانیه","Megabit/second","Mbps",1e6), ("gbps","گیگابیت بر ثانیه","Gigabit/second","Gbps",1e9),
 ("tbps","ترابیت بر ثانیه","Terabit/second","Tbps",1e12),
 ("bytes","بایت بر ثانیه","Byte/second","B/s",8), ("kbs","کیلوبایت بر ثانیه","Kilobyte/second","kB/s",8e3),
 ("mbs","مگابایت بر ثانیه","Megabyte/second","MB/s",8e6), ("gbs","گیگابایت بر ثانیه","Gigabyte/second","GB/s",8e9),
 ("kibs","کیبی‌بایت بر ثانیه","KiB/second","KiB/s",8*1024), ("mibs","مبی‌بایت بر ثانیه","MiB/second","MiB/s",8*1024**2),
 ("gibs","گیبی‌بایت بر ثانیه","GiB/second","GiB/s",8*1024**3),
])
# fuel economy base L/100km ; "r" = reciprocal: base = r / x
cat("fuel", "مصرف سوخت", "Fuel economy", "L/100km", "fuel", [
 ("l100km","لیتر در ۱۰۰ کیلومتر","Litres/100 km","L/100km",1),
 ("kml","کیلومتر بر لیتر","Kilometres/litre","km/L",None,{"r":100}),
 ("mpg_us","مایل بر گالن (آمریکا)","Miles/US gallon","mpg US",None,{"r":100*3.785411784/1.609344}),
 ("mpg_uk","مایل بر گالن (بریتانیا)","Miles/imperial gallon","mpg UK",None,{"r":100*4.54609/1.609344}),
 ("mpl","مایل بر لیتر","Miles/litre","mi/L",None,{"r":100/1.609344}),
 ("gal100mi","گالن در ۱۰۰ مایل (آمریکا)","US gallons/100 mi","gal/100mi",3.785411784/1.609344),
])
cat("density", "چگالی", "Density", "kg/m3", "density", [
 ("kgm3","کیلوگرم بر متر مکعب","kg/m³","kg/m³",1), ("gl","گرم بر لیتر","g/L","g/L",1), ("gml","گرم بر میلی‌لیتر","g/mL","g/mL",1000),
 ("gcm3","گرم بر سانتی‌متر مکعب","g/cm³","g/cm³",1000), ("kgl","کیلوگرم بر لیتر","kg/L","kg/L",1000),
 ("tm3","تن بر متر مکعب","t/m³","t/m³",1000), ("mgl","میلی‌گرم بر لیتر","mg/L","mg/L",1e-3),
 ("lbft3","پوند بر فوت مکعب","lb/ft³","lb/ft³",16.018463373960138), ("lbin3","پوند بر اینچ مکعب","lb/in³","lb/in³",27679.904710203125),
 ("lbgal","پوند بر گالن (آمریکا)","lb/US gal","lb/gal",119.82642731689663), ("ozin3","اونس بر اینچ مکعب","oz/in³","oz/in³",1729.9940443876953),
])
cat("flow", "دبی حجمی", "Volumetric flow", "m3/s", "flow", [
 ("m3s","متر مکعب بر ثانیه","m³/s","m³/s",1), ("m3h","متر مکعب بر ساعت","m³/h","m³/h",1/3600),
 ("m3d","متر مکعب بر روز","m³/day","m³/d",1/86400),
 ("ls","لیتر بر ثانیه","Litre/second","L/s",1e-3), ("lmin","لیتر بر دقیقه","Litre/minute","L/min",1e-3/60),
 ("lh","لیتر بر ساعت","Litre/hour","L/h",1e-3/3600), ("mlmin","میلی‌لیتر بر دقیقه","mL/minute","mL/min",1e-6/60),
 ("gpm","گالن بر دقیقه (آمریکا)","US gallon/minute","gpm",3.785411784e-3/60),
 ("cfm","فوت مکعب بر دقیقه","ft³/minute","cfm",0.028316846592/60), ("cfs","فوت مکعب بر ثانیه","ft³/second","cfs",0.028316846592),
 ("bpd","بشکه در روز","Barrel/day","bbl/d",0.158987294928/86400),
])
cat("massflow", "دبی جرمی", "Mass flow", "kg/s", "flow", [
 ("kgs","کیلوگرم بر ثانیه","kg/s","kg/s",1), ("kgh","کیلوگرم بر ساعت","kg/h","kg/h",1/3600), ("gs","گرم بر ثانیه","g/s","g/s",1e-3),
 ("th","تن بر ساعت","t/h","t/h",1000/3600), ("lbs","پوند بر ثانیه","lb/s","lb/s",0.45359237), ("lbh","پوند بر ساعت","lb/h","lb/h",0.45359237/3600),
])
cat("viscosity", "گرانروی دینامیکی", "Dynamic viscosity", "Pa·s", "drop", [
 ("pas","پاسکال‌ثانیه","Pascal-second","Pa·s",1), ("mpas","میلی‌پاسکال‌ثانیه","Millipascal-second","mPa·s",1e-3),
 ("p","پواز","Poise","P",0.1), ("cp","سانتی‌پواز","Centipoise","cP",1e-3), ("lbfts","پوند بر فوت‌ثانیه","lb/(ft·s)","lb/(ft·s)",1.4881639435695537),
])
cat("kinviscosity", "گرانروی سینماتیکی", "Kinematic viscosity", "m2/s", "drop", [
 ("m2s","متر مربع بر ثانیه","m²/s","m²/s",1), ("st","استوکس","Stokes","St",1e-4), ("cst","سانتی‌استوکس","Centistokes","cSt",1e-6),
 ("mm2s","میلی‌متر مربع بر ثانیه","mm²/s","mm²/s",1e-6), ("ft2s","فوت مربع بر ثانیه","ft²/s","ft²/s",0.09290304),
])
cat("illuminance", "شدت روشنایی (روشنایی‌دهی)", "Illuminance", "lx", "bulb", [
 ("lx","لوکس","Lux","lx",1), ("klx","کیلولوکس","Kilolux","klx",1e3), ("nox","ناکس","Nox","nx",1e-3),
 ("fc","فوت-کندل","Foot-candle","fc",10.763910416709722), ("ph","فوت","Phot","ph",1e4),
])
cat("luminance", "درخشندگی", "Luminance", "cd/m2", "bulb", [
 ("nit","نیت (cd/m²)","Nit","nt",1), ("sb","استیلب","Stilb","sb",1e4), ("lambert","لامبرت","Lambert","L",1e4/PI),
 ("fl","فوت-لامبرت","Foot-lambert","fL",3.4262590996353905),
])
cat("dose_eq", "دوز معادل پرتو", "Radiation equivalent dose", "Sv", "radiation", [
 ("sv","سیورت","Sievert","Sv",1), ("msv","میلی‌سیورت","Millisievert","mSv",1e-3), ("usv","میکروسیورت","Microsievert","µSv",1e-6),
 ("rem","رم","Rem","rem",0.01), ("mrem","میلی‌رم","Millirem","mrem",1e-5),
])
cat("dose_abs", "دوز جذبی پرتو", "Absorbed dose", "Gy", "radiation", [
 ("gy","گری","Gray","Gy",1), ("mgy","میلی‌گری","Milligray","mGy",1e-3), ("ugy","میکروگری","Microgray","µGy",1e-6),
 ("rad","راد","Rad","rad",0.01), ("jkg","ژول بر کیلوگرم","Joule/kilogram","J/kg",1),
])
cat("radioactivity", "پرتوزایی (اکتیویته)", "Radioactivity", "Bq", "radiation", [
 ("bq","بکرل","Becquerel","Bq",1), ("kbq","کیلوبکرل","Kilobecquerel","kBq",1e3), ("mbq","مگابکرل","Megabecquerel","MBq",1e6),
 ("gbq","گیگابکرل","Gigabecquerel","GBq",1e9), ("ci","کوری","Curie","Ci",3.7e10), ("mci","میلی‌کوری","Millicurie","mCi",3.7e7),
 ("uci","میکروکوری","Microcurie","µCi",3.7e4), ("rd","رادرفورد","Rutherford","Rd",1e6), ("dpm","واپاشی در دقیقه","Disintegrations/min","dpm",1/60),
])
cat("exposure", "پرتوگیری (اکسپوژر)", "Radiation exposure", "C/kg", "radiation", [
 ("ckg","کولن بر کیلوگرم","Coulomb/kilogram","C/kg",1), ("mckg","میلی‌کولن بر کیلوگرم","mC/kg","mC/kg",1e-3),
 ("r","رونتگن","Roentgen","R",2.58e-4), ("mr","میلی‌رونتگن","Milliroentgen","mR",2.58e-7),
])
cat("voltage", "ولتاژ (اختلاف پتانسیل)", "Voltage", "V", "electric", [
 ("uv","میکروولت","Microvolt","µV",1e-6), ("mv","میلی‌ولت","Millivolt","mV",1e-3), ("v","ولت","Volt","V",1),
 ("kv","کیلوولت","Kilovolt","kV",1e3), ("megav","مگاولت","Megavolt","MV",1e6), ("abv","آب‌ولت","Abvolt","abV",1e-8),
 ("statv","استات‌ولت","Statvolt","statV",299.792458),
])
cat("current", "جریان الکتریکی", "Electric current", "A", "electric", [
 ("ua","میکروآمپر","Microampere","µA",1e-6), ("ma","میلی‌آمپر","Milliampere","mA",1e-3), ("a","آمپر","Ampere","A",1),
 ("ka","کیلوآمپر","Kiloampere","kA",1e3), ("aba","آب‌آمپر (بیوت)","Abampere","abA",10), ("stata","استات‌آمپر","Statampere","statA",3.3356409519815204e-10),
])
cat("resistance", "مقاومت الکتریکی", "Electric resistance", "ohm", "electric", [
 ("uohm","میکرواهم","Microohm","µΩ",1e-6), ("mohm","میلی‌اهم","Milliohm","mΩ",1e-3), ("ohm","اهم","Ohm","Ω",1),
 ("kohm","کیلواهم","Kiloohm","kΩ",1e3), ("megohm","مگااهم","Megaohm","MΩ",1e6), ("gohm","گیگااهم","Gigaohm","GΩ",1e9),
 ("abohm","آب‌اهم","Abohm","abΩ",1e-9), ("statohm","استات‌اهم","Statohm","statΩ",898755178736.818),
])
cat("conductance", "رسانایی الکتریکی", "Conductance", "S", "electric", [
 ("s","زیمنس","Siemens","S",1), ("ms","میلی‌زیمنس","Millisiemens","mS",1e-3), ("us","میکروزیمنس","Microsiemens","µS",1e-6),
 ("mho","مو","Mho","℧",1),
])
cat("charge", "بار الکتریکی", "Electric charge", "C", "battery", [
 ("e","بار بنیادی","Elementary charge","e",1.602176634e-19), ("statc","استات‌کولن","Statcoulomb (Fr)","statC",3.3356409519815204e-10),
 ("nc","نانوکولن","Nanocoulomb","nC",1e-9), ("uc","میکروکولن","Microcoulomb","µC",1e-6), ("mc","میلی‌کولن","Millicoulomb","mC",1e-3),
 ("c","کولن","Coulomb","C",1), ("abc","آب‌کولن","Abcoulomb","abC",10), ("mah","میلی‌آمپر‌ساعت","Milliampere-hour","mAh",3.6),
 ("ah","آمپر‌ساعت","Ampere-hour","Ah",3600), ("faraday","فارادی","Faraday","F",96485.33212331001),
])
cat("capacitance", "ظرفیت خازنی", "Capacitance", "F", "electric", [
 ("pf","پیکوفاراد","Picofarad","pF",1e-12), ("nf","نانوفاراد","Nanofarad","nF",1e-9), ("uf","میکروفاراد","Microfarad","µF",1e-6),
 ("mf","میلی‌فاراد","Millifarad","mF",1e-3), ("f","فاراد","Farad","F",1), ("abf","آب‌فاراد","Abfarad","abF",1e9),
 ("statf","استات‌فاراد","Statfarad","statF",1.1126500560536185e-12),
])
cat("inductance", "القاوری (اندوکتانس)", "Inductance", "H", "electric", [
 ("nh","نانوهانری","Nanohenry","nH",1e-9), ("uh","میکروهانری","Microhenry","µH",1e-6), ("mh","میلی‌هانری","Millihenry","mH",1e-3),
 ("h","هانری","Henry","H",1), ("abh","آب‌هانری","Abhenry","abH",1e-9),
])
cat("magflux_density", "چگالی شار مغناطیسی", "Magnetic flux density", "T", "magnet", [
 ("t","تسلا","Tesla","T",1), ("mt","میلی‌تسلا","Millitesla","mT",1e-3), ("ut","میکروتسلا","Microtesla","µT",1e-6),
 ("ntesla","نانوتسلا","Nanotesla","nT",1e-9), ("g","گاوس","Gauss","G",1e-4), ("mg","میلی‌گاوس","Milligauss","mG",1e-7),
 ("gamma","گاما","Gamma","γ",1e-9),
])
cat("magflux", "شار مغناطیسی", "Magnetic flux", "Wb", "magnet", [
 ("wb","وبر","Weber","Wb",1), ("mwb","میلی‌وبر","Milliweber","mWb",1e-3), ("uwb","میکرووبر","Microweber","µWb",1e-6),
 ("mx","ماکسول","Maxwell","Mx",1e-8), ("vs","ولت‌ثانیه","Volt-second","V·s",1),
])
cat("magfield", "شدت میدان مغناطیسی", "Magnetic field strength", "A/m", "magnet", [
 ("am","آمپر بر متر","Ampere/metre","A/m",1), ("kam","کیلوآمپر بر متر","Kiloampere/metre","kA/m",1e3),
 ("oe","اورستد","Oersted","Oe",1000/(4*PI)),
])
cat("sound", "فشار صوت", "Sound pressure", "Pa", "sound", [
 ("upa","میکروپاسکال","Micropascal","µPa",1e-6), ("mpa","میلی‌پاسکال","Millipascal","mPa",1e-3), ("pa","پاسکال","Pascal","Pa",1),
 ("dbspl","دسی‌بل فشار صوت (SPL)","Decibel SPL (re 20 µPa)","dB SPL","dbspl"),
], note="dB SPL = 20·log10(p / 20 µPa)")
cat("sound_intensity", "شدت صوت", "Sound intensity", "W/m2", "sound", [
 ("wm2","وات بر متر مربع","Watt/m²","W/m²",1), ("mwm2","میلی‌وات بر متر مربع","mW/m²","mW/m²",1e-3),
 ("uwcm2","میکروات بر سانتی‌متر مربع","µW/cm²","µW/cm²",1e-2),
 ("dbsil","دسی‌بل شدت صوت (SIL)","Decibel SIL (re 1 pW/m²)","dB SIL","dbsil"),
], note="dB SIL = 10·log10(I / 1e-12 W/m²)")
cat("level", "نسبت لگاریتمی (سطح)", "Level ratio", "dB", "sound", [
 ("db","دسی‌بل","Decibel","dB",1), ("bel","بل","Bel","B",10), ("np","نپر","Neper (field)","Np",20/math.log(10)),
 ("powratio","نسبت توان","Power ratio","×P","powratio"), ("ampratio","نسبت دامنه","Amplitude ratio","×A","ampratio"),
])
cat("typography", "حروف‌نگاری و نمایشگر", "Typography", "m", "font", [
 ("pt","پوینت","Point (1/72 in)","pt",0.0254/72), ("pica","پایکا","Pica","pc",0.0254/6), ("px96","پیکسل (۹۶ dpi)","Pixel @96dpi","px",0.0254/96),
 ("twip","تویپ","Twip","twip",0.0254/1440), ("mm","میلی‌متر","Millimetre","mm",1e-3), ("in","اینچ","Inch","in",0.0254),
 ("q","کیو (¼ میلی‌متر)","Q (quarter-mm)","Q",2.5e-4),
])
cat("heatflux", "شار گرمایی", "Heat flux & thermal", "W/m2", "fire", [
 ("wm2","وات بر متر مربع","W/m²","W/m²",1), ("kwm2","کیلووات بر متر مربع","kW/m²","kW/m²",1e3),
 ("btuhft2","بی‌تی‌یو بر ساعت فوت مربع","BTU/(h·ft²)","BTU/h·ft²",3.154590745),
 ("calcm2s","کالری بر سانتی‌متر مربع ثانیه","cal/(cm²·s)","cal/cm²s",41840),
])
cat("concentration", "غلظت جرمی محلول", "Mass concentration", "kg/m3", "flask", [
 ("gl","گرم بر لیتر","g/L","g/L",1), ("mgl","میلی‌گرم بر لیتر (≈ppm آب)","mg/L","mg/L",1e-3), ("ugl","میکروگرم بر لیتر","µg/L","µg/L",1e-6),
 ("ugm3","میکروگرم بر متر مکعب","µg/m³","µg/m³",1e-9), ("mgdl","میلی‌گرم بر دسی‌لیتر","mg/dL","mg/dL",1e-2), ("gdl","گرم بر دسی‌لیتر","g/dL","g/dL",10),
])
out = {"version": 1, "categories": cats}
p = os.path.join(os.path.dirname(__file__), "../../assets/conv/units.json")
json.dump(out, open(p, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
n = sum(len(c["units"]) for c in cats)
print(len(cats), "categories", n, "units", sum(1 for c in cats for u in c["units"] if u.get("trad")), "traditional")
