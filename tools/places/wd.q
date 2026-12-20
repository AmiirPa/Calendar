SELECT ?item ?fa ?en ?coord WHERE {
  VALUES ?fa { "ابیانه"@fa "ماسوله"@fa "کندوان"@fa "میمند"@fa "ماخونیک"@fa "اورامان تخت"@fa "پالنگان"@fa "اصفهک"@fa "خرانق"@fa "فهرج"@fa "زیارت"@fa "فیلبند"@fa "قلعه رودخان"@fa "سرآقاسید"@fa "کریموند"@fa "ورکانه"@fa "هجیج"@fa "انجدان"@fa "طرزه"@fa "نیاسر"@fa }
  ?item rdfs:label ?fa; wdt:P17 wd:Q794; wdt:P625 ?coord .
  OPTIONAL { ?item rdfs:label ?en FILTER(lang(?en)="en") }
}
