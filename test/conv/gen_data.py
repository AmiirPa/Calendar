# Generates assets/conv/{cooking,sizes,currencies,tz_fa,wmo,market}.json
import json, os
D = os.path.join(os.path.dirname(__file__), "../../assets/conv/")
def w(name, obj): json.dump(obj, open(D+name, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
CUP = 236.5882365
ing = [ # id, fa, en, grams per US cup (King Arthur Baking ingredient weight chart & USDA, approx.)
 ("water","آب","Water",236.6), ("milk","شیر","Milk",242), ("yogurt","ماست","Yogurt",245), ("cream","خامه","Heavy cream",238),
 ("oil","روغن مایع","Vegetable oil",218), ("butter","کره","Butter",227), ("ghee","روغن حیوانی (گی)","Ghee",215),
 ("honey","عسل","Honey",340), ("syrup","شیره / سیروپ","Syrup",322), ("tomato_paste","رب گوجه‌فرنگی","Tomato paste",262),
 ("flour","آرد سفید (همه‌منظوره)","All-purpose flour",125), ("bread_flour","آرد نان","Bread flour",127),
 ("ww_flour","آرد سبوس‌دار","Whole-wheat flour",120), ("rice_flour","آرد برنج","Rice flour",158),
 ("chickpea_flour","آرد نخودچی","Chickpea flour",90), ("cornstarch","نشاسته ذرت","Cornstarch",120),
 ("sugar","شکر","Granulated sugar",200), ("powdered_sugar","پودر قند","Powdered sugar",120),
 ("brown_sugar","شکر قهوه‌ای","Brown sugar (packed)",213), ("cocoa","پودر کاکائو","Cocoa powder",85),
 ("salt","نمک","Table salt",292), ("baking_powder","بیکینگ پودر","Baking powder",192), ("baking_soda","جوش شیرین","Baking soda",288),
 ("rice","برنج خام","Rice (uncooked)",190), ("lentils","عدس","Lentils",192), ("split_peas","لپه","Split peas",200),
 ("chickpeas","نخود خشک","Dried chickpeas",200), ("beans","لوبیا خشک","Dried beans",184), ("oats","جو دوسر","Rolled oats",90),
 ("walnuts","گردوی خردشده","Chopped walnuts",113), ("almonds","بادام","Almonds (whole)",143), ("pistachios","پسته","Pistachios",123),
 ("raisins","کشمش","Raisins",149), ("sesame","کنجد","Sesame seeds",142), ("coconut","نارگیل رنده‌شده","Shredded coconut",85),
 ("cheese","پنیر رنده‌شده","Grated cheese",113), ("breadcrumbs","پودر سوخاری","Breadcrumbs",112), ("coffee","قهوه آسیاب‌شده","Ground coffee",85),
]
vol = [("ml","میلی‌لیتر","Millilitre","mL",1), ("l","لیتر","Litre","L",1000),
 ("tsp","قاشق چای‌خوری","Teaspoon","tsp",5), ("dsp","قاشق مرباخوری","Dessert spoon","dsp",10), ("tbsp","قاشق غذاخوری","Tablespoon","tbsp",15),
 ("estekan","استکان (تقریبی)","Tea glass (approx.)","استکان",100),
 ("cup_ir","پیمانه","Cup (Iranian recipes, 240 mL)","پیمانه",240), ("glass_ir","لیوان","Glass (250 mL)","لیوان",250),
 ("cup_us","پیمانه آمریکایی","US cup","cup",CUP), ("cup_m","پیمانه متریک","Metric cup","cup m",250),
 ("tsp_us","قاشق چای‌خوری آمریکایی","US teaspoon","tsp US",4.92892159375), ("tbsp_us","قاشق غذاخوری آمریکایی","US tablespoon","tbsp US",14.78676478125),
 ("floz","اونس مایع","US fluid ounce","fl oz",29.5735295625), ("pint","پاینت آمریکایی","US pint","pt",473.176473)]
mass = [("g","گرم","Gram","g",1), ("kg","کیلوگرم","Kilogram","kg",1000), ("oz","اونس","Ounce","oz",28.349523125),
 ("lb","پوند","Pound","lb",453.59237), ("mesghal","مثقال","Mesghal","مثقال",4.608), ("sir","سیر","Sir","سیر",75)]
w("cooking.json", {"note":"Densities approximate, from grams per US cup (King Arthur Baking ingredient weight chart).",
  "ingredients":[{"id":a,"fa":b,"en":c,"gml":round(g/CUP,5)} for a,b,c,g in ing],
  "volume":[{"id":a,"fa":b,"en":c,"sym":s,"ml":m} for a,b,c,s,m in vol],
  "mass":[{"id":a,"fa":b,"en":c,"sym":s,"g":m} for a,b,c,s,m in mass]})
# ------------- sizes: tables of rows; IR = EU for shoes and clothing (Iranian shops use European numbering)
def tbl(id, fa, en, cols, rows, note=""):
    return {"id":id,"fa":fa,"en":en,"cols":cols,"rows":rows,"note":note}
shoe_m = [[38.5,5.5,6,24],[39,6,6.5,24.5],[40,6,7,25],[40.5,6.5,7.5,25.5],[41,7,8,26],[42,7.5,8.5,26.5],[42.5,8,9,27],
 [43,8.5,9.5,27.5],[44,9,10,28],[44.5,9.5,10.5,28.5],[45,10,11,29],[45.5,10.5,11.5,29.5],[46,11,12,30],[47,12,13,31],[48.5,13,14,32]]
shoe_w = [[35.5,2.5,5,22],[36,3,5.5,22.5],[36.5,3.5,6,23],[37.5,4,6.5,23.5],[38,4.5,7,24],[38.5,5,7.5,24.5],[39,5.5,8,25],
 [40,6,8.5,25.5],[40.5,6.5,9,26],[41,7,9.5,26.5],[42,7.5,10,27],[42.5,8,10.5,27.5],[43,8.5,11,28],[44,9.5,12,29]]
shoe_k = [[16,0,1,9.5],[17,1,2,10.5],[18,2,3,11],[19,3,4,11.5],[20,4,5,12.5],[21,5,6,13],[22,6,7,13.5],[23,6.5,7.5,14],[24,7.5,8.5,15],
 [25,8,9,15.5],[26,8.5,9.5,16],[27,9.5,10.5,16.5],[28,10,11,17],[29,11,12,18],[30,12,13,18.5],[31,12.5,13.5,19],[32,13,1,19.5],[33,1,2,20.5],[34,2,3,21],[35,2.5,3.5,22]]
cols_shoe = [{"id":"ir","fa":"ایران","en":"IR"},{"id":"eu","fa":"اروپا","en":"EU"},{"id":"uk","fa":"انگلیس","en":"UK"},{"id":"us","fa":"آمریکا","en":"US"},{"id":"cm","fa":"طول پا (سانتی‌متر)","en":"Foot length cm"}]
def shoe(rows): return [[r[0]]+r for r in rows]
women = [[32,"XXS",4,0],[34,"XS",6,2],[36,"S",8,4],[38,"M",10,6],[40,"M",12,8],[42,"L",14,10],[44,"XL",16,12],[46,"XXL",18,14],[48,"3XL",20,16],[50,"4XL",22,18]]
men = [[44,"XS",34,34],[46,"S",36,36],[48,"M",38,38],[50,"L",40,40],[52,"XL",42,42],[54,"XXL",44,44],[56,"3XL",46,46],[58,"4XL",48,48],[60,"5XL",50,50]]
collar = [[37,37,14.5,"S"],[38,38,15,"S"],[39,39,15.5,"M"],[40,40,15.75,"M"],[41,41,16,"L"],[42,42,16.5,"L"],[43,43,17,"XL"],[44,44,17.5,"XL"],[45,45,18,"XXL"],[46,46,18.5,"XXL"]]
pants = [[42,42,26,26],[44,44,28,28],[46,46,30,30],[48,48,32,32],[50,50,34,34],[52,52,36,36],[54,54,38,38],[56,56,40,40],[58,58,42,42],[60,60,44,44]]
uk_ring = {3:"F",3.5:"G",4:"H",4.5:"I",5:"J½",5.5:"K½",6:"L½",6.5:"M½",7:"N½",7.5:"O½",8:"P½",8.5:"Q½",9:"R½",9.5:"S½",10:"T½",10.5:"U½",11:"V½",11.5:"W½",12:"X½",12.5:"Z",13:"Z+1"}
import math
ring = []
for us in [3+0.5*i for i in range(21)]:
    d = 11.63 + 0.8128*us
    ring.append([round(math.pi*d,1), round(math.pi*d,1), us, uk_ring[us], round(d,2)])
w("sizes.json", {"note":"IR = EU numbering (Iranian shops use European sizes). Charts are typical brand-average; individual brands vary.",
 "tables":[
  tbl("shoe_men","کفش مردانه","Men's shoes",cols_shoe,shoe(shoe_m)),
  tbl("shoe_women","کفش زنانه","Women's shoes",cols_shoe,shoe(shoe_w)),
  tbl("shoe_kids","کفش بچگانه","Kids' shoes",cols_shoe,shoe(shoe_k),"UK/US kids sizes restart after 13 (youth)"),
  tbl("women_clothing","لباس زنانه","Women's clothing",[{"id":"ir","fa":"ایران","en":"IR"},{"id":"eu","fa":"اروپا","en":"EU"},{"id":"intl","fa":"بین‌المللی","en":"Intl"},{"id":"uk","fa":"انگلیس","en":"UK"},{"id":"us","fa":"آمریکا","en":"US"}],[[r[0]]+r for r in women]),
  tbl("men_clothing","کت و پیراهن مردانه (سینه)","Men's suits/jackets",[{"id":"ir","fa":"ایران","en":"IR"},{"id":"eu","fa":"اروپا","en":"EU"},{"id":"intl","fa":"بین‌المللی","en":"Intl"},{"id":"uk","fa":"انگلیس","en":"UK"},{"id":"us","fa":"آمریکا","en":"US"}],[[r[0]]+r for r in men]),
  tbl("men_collar","یقه پیراهن مردانه","Men's shirt collar",[{"id":"ir","fa":"ایران (سانتی‌متر)","en":"IR cm"},{"id":"eu","fa":"اروپا","en":"EU"},{"id":"us","fa":"آمریکا/انگلیس (اینچ)","en":"US/UK in"},{"id":"intl","fa":"بین‌المللی","en":"Intl"}],collar),
  tbl("men_pants","شلوار مردانه (کمر)","Men's trousers waist",[{"id":"ir","fa":"ایران","en":"IR"},{"id":"eu","fa":"اروپا","en":"EU"},{"id":"us","fa":"آمریکا (اینچ کمر)","en":"US waist in"},{"id":"uk","fa":"انگلیس","en":"UK"}],pants),
  tbl("ring","انگشتر","Ring",[{"id":"ir","fa":"ایران (محیط mm)","en":"IR"},{"id":"eu","fa":"اروپا/ISO (محیط mm)","en":"EU/ISO"},{"id":"us","fa":"آمریکا","en":"US"},{"id":"uk","fa":"انگلیس","en":"UK"},{"id":"dia","fa":"قطر (mm)","en":"Diameter mm"}],ring,"US diameter = 11.63 + 0.8128·size mm"),
 ]})
cur = [("USD","دلار آمریکا","US Dollar","$"),("EUR","یورو","Euro","€"),("GBP","پوند انگلیس","British Pound","£"),("IRR","ریال ایران","Iranian Rial","﷼"),
 ("AED","درهم امارات","UAE Dirham","د.إ"),("TRY","لیر ترکیه","Turkish Lira","₺"),("CNY","یوان چین","Chinese Yuan","¥"),("JPY","ین ژاپن","Japanese Yen","¥"),
 ("CHF","فرانک سوئیس","Swiss Franc","Fr"),("CAD","دلار کانادا","Canadian Dollar","$"),("AUD","دلار استرالیا","Australian Dollar","$"),("NZD","دلار نیوزیلند","New Zealand Dollar","$"),
 ("RUB","روبل روسیه","Russian Ruble","₽"),("INR","روپیه هند","Indian Rupee","₹"),("PKR","روپیه پاکستان","Pakistani Rupee","₨"),("AFN","افغانی افغانستان","Afghan Afghani","؋"),
 ("IQD","دینار عراق","Iraqi Dinar","ع.د"),("KWD","دینار کویت","Kuwaiti Dinar","د.ك"),("SAR","ریال عربستان","Saudi Riyal","﷼"),("QAR","ریال قطر","Qatari Riyal","﷼"),
 ("OMR","ریال عمان","Omani Rial","﷼"),("BHD","دینار بحرین","Bahraini Dinar","BD"),("AMD","درام ارمنستان","Armenian Dram","֏"),("AZN","منات آذربایجان","Azerbaijani Manat","₼"),
 ("GEL","لاری گرجستان","Georgian Lari","₾"),("TMT","منات ترکمنستان","Turkmen Manat","m"),("TJS","سامانی تاجیکستان","Tajik Somoni","SM"),("KZT","تنگه قزاقستان","Kazakh Tenge","₸"),
 ("UZS","سوم ازبکستان","Uzbek Som","soʻm"),("SEK","کرون سوئد","Swedish Krona","kr"),("NOK","کرون نروژ","Norwegian Krone","kr"),("DKK","کرون دانمارک","Danish Krone","kr"),
 ("PLN","زلوتی لهستان","Polish Zloty","zł"),("CZK","کرون چک","Czech Koruna","Kč"),("HUF","فورینت مجارستان","Hungarian Forint","Ft"),("RON","لئو رومانی","Romanian Leu","lei"),
 ("BGN","لف بلغارستان","Bulgarian Lev","лв"),("UAH","گریونا اوکراین","Ukrainian Hryvnia","₴"),("BYN","روبل بلاروس","Belarusian Ruble","Br"),("HKD","دلار هنگ‌کنگ","Hong Kong Dollar","$"),
 ("SGD","دلار سنگاپور","Singapore Dollar","$"),("MYR","رینگیت مالزی","Malaysian Ringgit","RM"),("THB","بات تایلند","Thai Baht","฿"),("IDR","روپیه اندونزی","Indonesian Rupiah","Rp"),
 ("KRW","وون کره جنوبی","South Korean Won","₩"),("PHP","پزو فیلیپین","Philippine Peso","₱"),("VND","دانگ ویتنام","Vietnamese Dong","₫"),("BRL","رئال برزیل","Brazilian Real","R$"),
 ("MXN","پزو مکزیک","Mexican Peso","$"),("ARS","پزو آرژانتین","Argentine Peso","$"),("ZAR","راند آفریقای جنوبی","South African Rand","R"),("EGP","پوند مصر","Egyptian Pound","£"),
 ("SYP","پوند سوریه","Syrian Pound","£"),("LBP","پوند لبنان","Lebanese Pound","£"),("JOD","دینار اردن","Jordanian Dinar","JD"),("ILS","شِکِل","Israeli Shekel","₪"),
 ("MAD","درهم مراکش","Moroccan Dirham","د.م."),("TND","دینار تونس","Tunisian Dinar","د.ت"),("DZD","دینار الجزایر","Algerian Dinar","د.ج"),("LKR","روپیه سریلانکا","Sri Lankan Rupee","Rs"),
 ("BDT","تاکای بنگلادش","Bangladeshi Taka","৳"),("NPR","روپیه نپال","Nepalese Rupee","Rs"),("ISK","کرون ایسلند","Icelandic Krona","kr"),("NGN","نایرا نیجریه","Nigerian Naira","₦"),
 ("KES","شیلینگ کنیا","Kenyan Shilling","KSh"),("CLP","پزو شیلی","Chilean Peso","$"),("COP","پزو کلمبیا","Colombian Peso","$"),("TWD","دلار تایوان","New Taiwan Dollar","NT$"),
 ("KGS","سوم قرقیزستان","Kyrgyz Som","с"),("MNT","توگریک مغولستان","Mongolian Tögrög","₮"),("YER","ریال یمن","Yemeni Rial","﷼"),("LYD","دینار لیبی","Libyan Dinar","ل.د"),
 ("XAU","اونس طلا","Gold (troy oz)","XAU"),("XAG","اونس نقره","Silver (troy oz)","XAG")]
w("currencies.json", {"currencies":[{"code":a,"fa":b,"en":c,"sym":d} for a,b,c,d in cur]})
# Iranian free market (tgju.org public ajax.json keys) -> meaning. unit: per how many units of the foreign currency the price is quoted.
market = [("price_dollar_rl","USD","دلار آمریکا","US Dollar",1,"currency"),("price_eur","EUR","یورو","Euro",1,"currency"),
 ("price_gbp","GBP","پوند انگلیس","British Pound",1,"currency"),("price_aed","AED","درهم امارات","UAE Dirham",1,"currency"),
 ("price_try","TRY","لیر ترکیه","Turkish Lira",1,"currency"),("price_cny","CNY","یوان چین","Chinese Yuan",1,"currency"),
 ("price_jpy","JPY","ین ژاپن (۱۰۰ ین)","Japanese Yen (100)",100,"currency"),("price_chf","CHF","فرانک سوئیس","Swiss Franc",1,"currency"),
 ("price_cad","CAD","دلار کانادا","Canadian Dollar",1,"currency"),("price_aud","AUD","دلار استرالیا","Australian Dollar",1,"currency"),
 ("price_rub","RUB","روبل روسیه","Russian Ruble",1,"currency"),("price_iqd","IQD","دینار عراق","Iraqi Dinar",1,"currency"),
 ("price_afn","AFN","افغانی","Afghan Afghani",1,"currency"),("price_kwd","KWD","دینار کویت","Kuwaiti Dinar",1,"currency"),
 ("price_sar","SAR","ریال عربستان","Saudi Riyal",1,"currency"),("price_qar","QAR","ریال قطر","Qatari Riyal",1,"currency"),
 ("price_omr","OMR","ریال عمان","Omani Rial",1,"currency"),("price_inr","INR","روپیه هند","Indian Rupee",1,"currency"),
 ("price_amd","AMD","درام ارمنستان","Armenian Dram",1,"currency"),("price_azn","AZN","منات آذربایجان","Azerbaijani Manat",1,"currency"),
 ("price_gel","GEL","لاری گرجستان","Georgian Lari",1,"currency"),("price_sek","SEK","کرون سوئد","Swedish Krona",1,"currency"),
 ("price_nok","NOK","کرون نروژ","Norwegian Krone",1,"currency"),("price_dkk","DKK","کرون دانمارک","Danish Krone",1,"currency"),
 ("price_myr","MYR","رینگیت مالزی","Malaysian Ringgit",1,"currency"),("price_thb","THB","بات تایلند","Thai Baht",1,"currency"),
 ("price_hkd","HKD","دلار هنگ‌کنگ","Hong Kong Dollar",1,"currency"),("price_sgd","SGD","دلار سنگاپور","Singapore Dollar",1,"currency"),
 ("price_pkr","PKR","روپیه پاکستان","Pakistani Rupee",1,"currency"),("price_bhd","BHD","دینار بحرین","Bahraini Dinar",1,"currency"),
 ("sekee","COIN_EMAMI","سکه امامی","Emami gold coin",1,"coin"),("sekeb","COIN_BAHAR","سکه بهار آزادی","Bahar Azadi coin",1,"coin"),
 ("nim","COIN_HALF","نیم سکه","Half coin",1,"coin"),("rob","COIN_QUARTER","ربع سکه","Quarter coin",1,"coin"),("gerami","COIN_GRAM","سکه گرمی","Gerami coin",1,"coin"),
 ("geram18","GOLD18","طلای ۱۸ عیار (گرم)","Gold 18k per gram",1,"gold"),("geram24","GOLD24","طلای ۲۴ عیار (گرم)","Gold 24k per gram",1,"gold"),
 ("mesghal","MESGHAL","مثقال طلا (آبشده)","Gold mesghal (melted, 705)",1,"gold"),
 ("ons","XAU_USD","انس طلا (دلار)","Gold ounce (USD)",1,"global"),("silver","XAG_USD","انس نقره (دلار)","Silver ounce (USD)",1,"global"),
 ("platinum","XPT_USD","انس پلاتین (دلار)","Platinum ounce (USD)",1,"global"),("palladium","XPD_USD","انس پالادیوم (دلار)","Palladium ounce (USD)",1,"global")]
w("market.json", {"source":"https://call1.tgju.org/ajax.json","unit":"IRR","items":[{"key":k,"code":c,"fa":f,"en":e,"per":p,"kind":kd} for k,c,f,e,p,kd in market]})
tz = {"Asia/Tehran":"تهران","Asia/Kabul":"کابل","Asia/Dushanbe":"دوشنبه","Asia/Baku":"باکو","Asia/Yerevan":"ایروان","Asia/Tbilisi":"تفلیس",
 "Asia/Baghdad":"بغداد","Asia/Kuwait":"کویت","Asia/Riyadh":"ریاض","Asia/Qatar":"دوحه","Asia/Bahrain":"منامه","Asia/Dubai":"دبی","Asia/Muscat":"مسقط",
 "Asia/Karachi":"کراچی","Asia/Kolkata":"دهلی / بمبئی","Asia/Kathmandu":"کاتماندو","Asia/Dhaka":"داکا","Asia/Tashkent":"تاشکند","Asia/Ashgabat":"عشق‌آباد",
 "Asia/Almaty":"آلماتی","Asia/Bishkek":"بیشکک","Asia/Damascus":"دمشق","Asia/Beirut":"بیروت","Asia/Amman":"امان","Asia/Jerusalem":"قدس",
 "Asia/Bangkok":"بانکوک","Asia/Jakarta":"جاکارتا","Asia/Kuala_Lumpur":"کوالالامپور","Asia/Singapore":"سنگاپور","Asia/Shanghai":"پکن / شانگهای",
 "Asia/Hong_Kong":"هنگ‌کنگ","Asia/Taipei":"تایپه","Asia/Seoul":"سئول","Asia/Tokyo":"توکیو","Asia/Manila":"مانیل","Asia/Ho_Chi_Minh":"هوشی‌مین",
 "Asia/Colombo":"کلمبو","Asia/Yangon":"یانگون","Asia/Ulaanbaatar":"اولان‌باتور","Asia/Vladivostok":"ولادی‌وستوک","Asia/Novosibirsk":"نووسیبیرسک",
 "Asia/Yekaterinburg":"یکاترینبورگ","Asia/Kamchatka":"کامچاتکا","Asia/Sanaa":"صنعا","Asia/Nicosia":"نیکوزیا",
 "Europe/Istanbul":"استانبول","Europe/Moscow":"مسکو","Europe/London":"لندن","Europe/Dublin":"دوبلین","Europe/Lisbon":"لیسبون","Europe/Paris":"پاریس",
 "Europe/Berlin":"برلین","Europe/Rome":"رم","Europe/Madrid":"مادرید","Europe/Amsterdam":"آمستردام","Europe/Brussels":"بروکسل","Europe/Vienna":"وین",
 "Europe/Zurich":"زوریخ","Europe/Stockholm":"استکهلم","Europe/Oslo":"اسلو","Europe/Copenhagen":"کپنهاگ","Europe/Helsinki":"هلسینکی","Europe/Warsaw":"ورشو",
 "Europe/Prague":"پراگ","Europe/Budapest":"بوداپست","Europe/Athens":"آتن","Europe/Bucharest":"بخارست","Europe/Sofia":"صوفیه","Europe/Kyiv":"کی‌یف",
 "Europe/Minsk":"مینسک","Europe/Belgrade":"بلگراد","Europe/Luxembourg":"لوکزامبورگ",
 "Africa/Cairo":"قاهره","Africa/Johannesburg":"ژوهانسبورگ","Africa/Lagos":"لاگوس","Africa/Nairobi":"نایروبی","Africa/Casablanca":"کازابلانکا",
 "Africa/Algiers":"الجزیره","Africa/Tunis":"تونس","Africa/Tripoli":"طرابلس","Africa/Addis_Ababa":"آدیس‌آبابا","Africa/Khartoum":"خارطوم","Africa/Accra":"آکرا",
 "America/New_York":"نیویورک","America/Toronto":"تورنتو","America/Montreal":"مونترال","America/Chicago":"شیکاگو","America/Denver":"دنور","America/Phoenix":"فینیکس",
 "America/Los_Angeles":"لس‌آنجلس","America/Vancouver":"ونکوور","America/Anchorage":"انکوریج","Pacific/Honolulu":"هونولولو","America/Mexico_City":"مکزیکوسیتی",
 "America/Bogota":"بوگوتا","America/Lima":"لیما","America/Caracas":"کاراکاس","America/Santiago":"سانتیاگو","America/Sao_Paulo":"سائوپائولو",
 "America/Argentina/Buenos_Aires":"بوینس‌آیرس","America/Havana":"هاوانا","America/Halifax":"هالیفاکس","America/St_Johns":"سنت‌جانز",
 "Australia/Sydney":"سیدنی","Australia/Melbourne":"ملبورن","Australia/Brisbane":"بریزبن","Australia/Perth":"پرت","Australia/Adelaide":"آدلاید",
 "Pacific/Auckland":"اوکلند","Pacific/Fiji":"فیجی","Atlantic/Reykjavik":"ریکیاویک","UTC":"زمان هماهنگ جهانی (UTC)"}
w("tz_fa.json", tz)
wmo = [(0,"آسمان صاف","Clear sky","clear"),(1,"عمدتاً صاف","Mainly clear","mostly_clear"),(2,"نیمه‌ابری","Partly cloudy","partly_cloudy"),
 (3,"ابری (پوشیده)","Overcast","overcast"),(45,"مه","Fog","fog"),(48,"مه یخ‌زده","Depositing rime fog","fog_rime"),
 (51,"نم‌نم باران ملایم","Light drizzle","drizzle"),(53,"نم‌نم باران","Moderate drizzle","drizzle"),(55,"نم‌نم باران شدید","Dense drizzle","drizzle_heavy"),
 (56,"نم‌نم باران یخ‌زن ملایم","Light freezing drizzle","freezing_drizzle"),(57,"نم‌نم باران یخ‌زن شدید","Dense freezing drizzle","freezing_drizzle"),
 (61,"باران ملایم","Slight rain","rain_light"),(63,"باران","Moderate rain","rain"),(65,"باران شدید","Heavy rain","rain_heavy"),
 (66,"باران یخ‌زن ملایم","Light freezing rain","freezing_rain"),(67,"باران یخ‌زن شدید","Heavy freezing rain","freezing_rain"),
 (71,"برف ملایم","Slight snowfall","snow_light"),(73,"برف","Moderate snowfall","snow"),(75,"برف سنگین","Heavy snowfall","snow_heavy"),
 (77,"دانه‌های برف","Snow grains","snow_grains"),(80,"رگبار ملایم","Slight rain showers","showers"),(81,"رگبار باران","Moderate rain showers","showers"),
 (82,"رگبار شدید","Violent rain showers","showers_heavy"),(85,"رگبار برف ملایم","Slight snow showers","snow_showers"),(86,"رگبار برف شدید","Heavy snow showers","snow_showers"),
 (95,"رعد و برق","Thunderstorm","thunderstorm"),(96,"رعد و برق همراه با تگرگ ریز","Thunderstorm with slight hail","thunder_hail"),
 (97,"رعد و برق شدید","Heavy thunderstorm","thunderstorm_heavy"),(99,"رعد و برق همراه با تگرگ درشت","Thunderstorm with heavy hail","thunder_hail")]
w("wmo.json", {"source":"https://open-meteo.com/en/docs (WMO WW codes)","codes":[{"code":c,"fa":f,"en":e,"icon":i} for c,f,e,i in wmo]})
print("ok")
