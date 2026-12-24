import os as _os; NJ_ROOT = _os.environ.get('NJ_ROOT') or _os.path.abspath(_os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '..'))
p=NJ_ROOT + '/src/main/java/ir/nojum/calendar/app/Alerts.kt'; L=open(p).read().split('\n')
start=next(i for i,l in enumerate(L) if l.strip().startswith('"sc_pre", "sc_start"'))
end=max(i for i,l in enumerate(L) if 'Log.w(NjApp.TAG, "personal", t)' in l)
new=open(NJ_ROOT + '/tools12/alerts_branches_1203.kt.txt').read().rstrip('\n')
L[start:end+1]=new.split('\n')
s='\n'.join(L)
s=s.replace('private const val ID_SC = 100; private const val ID_HOUR = 101; private const val ID_PRAYER = 102; private const val ID_PERSONAL = 103; private const val ID_TODO = 104',
 'private const val ID_SC = 100; private const val ID_HOUR = 101; private const val ID_PRAYER = 102; private const val ID_PERSONAL = 103; private const val ID_TODO = 104; private const val ID_SAAD = 105; private const val ID_OCC = 106; const val ID_SAL = 107')
s=s.replace('private const val RC_TEST = 52','private const val RC_TEST = 52; private const val RC_SAAD = 53; private const val RC_OCC = 54; const val RC_SAL = 55')
s=s.replace('val z9 = java.time.LocalDate.now(zone(s)).atTime(9, 0)','val z9 = java.time.LocalDate.now(zone(s)).atTime(NotifTypes.at(s.kv, "reminder") / 60, NotifTypes.at(s.kv, "reminder") % 60)')
old='''            if (due != null) setClock(ctx, RC_TODO, "todo", due) else cancel(ctx, RC_TODO)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "todo", t) }'''
new2=old+'''
        // ---- v12.0.3: daily notifications at the user's time (sa'd/nahs of the day, today's occasions) + صلوات خاصه
        for ((t, rc) in listOf("saad" to RC_SAAD, "occasion" to RC_OCC)) try {
            if (NotifTypes.on(s.kv, t)) { val m = NotifTypes.at(s.kv, t); val d0 = java.time.LocalDate.now(zone(s)).atTime(m / 60, m % 60).atZone(zone(s)).toInstant().toEpochMilli()
                set(ctx, rc, t, if (d0 > now + 1000) d0 else d0 + 86_400_000L) } else cancel(ctx, rc)
        } catch (e: Throwable) { Log.w(NjApp.TAG, t, e) }
        try { Salawat.next(s, now)?.let { (at, slot) -> setClock(ctx, RC_SAL, "salawat", at, slot.toLong()) } ?: cancel(ctx, RC_SAL) } catch (e: Throwable) { Log.w(NjApp.TAG, "salawat", e) }'''
assert old in s; s=s.replace(old,new2)
s=s.replace('val quick = kind in setOf("prayer", "prayer_pre", "test", "todo", "personal")','val quick = kind in setOf("prayer", "prayer_pre", "test", "todo", "personal", "salawat")')
open(p,'w').write(s); print("patched", start, end)
