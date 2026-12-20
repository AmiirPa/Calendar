import ephem, jdatetime, datetime, sys
from hijri_converter import Gregorian
for s in sys.argv[1:]:
    d=datetime.datetime.fromisoformat(s)  # local +03:30
    u=d-datetime.timedelta(hours=3,minutes=30)
    m=ephem.Moon(ephem.Date(u)); 
    prev=ephem.previous_new_moon(ephem.Date(u)); nxtf=ephem.next_full_moon(ephem.Date(u)); prevf=ephem.previous_full_moon(ephem.Date(u))
    print(s, d.strftime('%A'), jdatetime.date.fromgregorian(date=d.date()), Gregorian(d.year,d.month,d.day).to_hijri(), 'illum %.1f'%m.phase, 'age %.2f d'%(ephem.Date(u)-prev), 'nextFull',ephem.localtime(nxtf), 'prevFull', ephem.localtime(prevf))
