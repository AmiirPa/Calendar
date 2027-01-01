package ir.nojum.calendar.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import ir.nojum.calendar.astro.MoonInScorpio
import ir.nojum.calendar.astro.ScorpioMode
import ir.nojum.calendar.cal.CalMath
import ir.nojum.calendar.cal.PrayerCalc
import ir.nojum.calendar.cal.PrayerTime
import ir.nojum.calendar.gfx.data.Real
import ir.nojum.calendar.gfx.ui.Fa
import ir.nojum.calendar.gfx.ui.Settings
import ir.nojum.calendar.gfx.ui.Theme
import ir.nojum.calendar.gfx.ui.Personal
import ir.nojum.calendar.gfx.ui.NotifTypes
import ir.nojum.calendar.ikh.Quality
import java.time.Instant
import java.time.ZoneId

/**
 * Exact alarms for: moon-in-Scorpio (pre-alert with user lead time, start, end), the start of each planetary hour
 * (refreshes the ongoing notification and optionally alerts per sa'd / nahs / mixed), and prayer times.
 * Times come from the verified modules: astro.MoonInScorpio (bisection, < 1 s) and ikh.PlanetaryHours over cal.PrayerCalc.
 * Exact when permitted (USE_EXACT_ALARM on 13+, SCHEDULE_EXACT_ALARM ≤ 12), otherwise inexact while-idle.
 * Everything is re-planned after each alarm, at boot, on time/zone change and whenever a setting changes.
 */
object Alerts {
    const val ACTION = "ir.nojum.calendar.ALERT"
    private const val RC_HOUR = 20; private const val RC_SC_PRE = 30; private const val RC_SC_START = 31; private const val RC_SC_END = 32; private const val RC_PRAYER = 40; private const val RC_PERSONAL = 50; private const val RC_TODO = 51; private const val RC_TEST = 52; private const val RC_SAAD = 53; private const val RC_OCC = 54; const val RC_SAL = 55; private const val RC_AYAT = 56; private const val RC_SNOOZE = 57; private const val RC_WPRAY = 58
    const val ACTION_ACT = "ir.nojum.calendar.ALERT_ACT"
    /** review 1-M1: own id — ID_PRAYER + 1 was ID_PERSONAL, so a pre-adhan replaced a birthday reminder and vice versa. */
    private const val ID_PREADHAN = 109
    private const val ID_SC = 100; private const val ID_HOUR = 101; private const val ID_PRAYER = 102; private const val ID_PERSONAL = 103; private const val ID_TODO = 104; private const val ID_SAAD = 105; private const val ID_OCC = 106; const val ID_SAL = 107; private const val ID_AYAT = 108
    @Volatile var zone: ZoneId = ZoneId.systemDefault()
    fun zone(s: Settings): ZoneId = AppZone.of(s).also { zone = it }

    fun mode(s: Settings) = if (s.scorpioMode == 1) ScorpioMode.CONSTELLATION else ScorpioMode.SIGN

    private fun pi(ctx: Context, rc: Int, kind: String, at: Long, extra: Long = 0) =
        PendingIntent.getBroadcast(ctx, rc, Intent(ctx, AlertReceiver::class.java).setAction(ACTION).putExtra("kind", kind).putExtra("at", at).putExtra("x", extra),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    // ---------------------------------------------------------------- v12.2 battery: ONE next-event alarm
    /** Every planner below only *records* its next time in [plan]; [commit] then registers a single waking alarm for the earliest
     *  entry (plus at most one non-waking RTC alarm for refresh-only entries). All entries due within [BATCH_MS] of that alarm fire
     *  together on the same wake-up, then everything is re-planned. Before v12.2 up to 14 separate alarms were registered.
     *  Alarm type (review M3): setAlarmClock only for an adhan that plays audio / opens the full-screen view (and the test alarm);
     *  every other user-facing alert is setExactAndAllowWhileIdle; informational ones (hour, Scorpio, daily sa'd/occasion) are
     *  setAndAllowWhileIdle (Doze may batch them a few minutes). */
    private class Ent(val rc: Int, val kind: String, val at: Long, val extra: Long, val type: Int)   // type 0 clock · 1 exact · 2 idle · 3 quiet
    private val plan = java.util.TreeMap<Int, Ent>()
    /** v12.4 (review N1): an alarm delivers only the entries that are really due (a small tolerance for an alarm that arrives a
     *  moment early). Before v12.4 everything within 60 s was fired together, so an adhan could sound up to a minute early and then
     *  again at its real time after the re-plan. */
    private const val DUE_TOLERANCE_MS = 2_000L
    private const val BATCH_MS = 60_000L
    /** v12.4 (review N2): one alarm per class — strong (alarm clock / exact) and informational (idle) never stand in for each other. */
    private const val RC_NEXT = 19; private const val RC_QUIET = 18; private const val RC_IDLE = 17
    private val LEGACY_RC = intArrayOf(20, 30, 31, 32, 40, 50, 51, 52, 53, 54, 55, 56, 57, 58)
    /** v12.4 (review N3): one lock for the whole plan — planning, committing and consuming never interleave. */
    private val planLock = Any()
    /** A pending «آزمایش» alarm; survives the plan reset at the start of [scheduleAll]. */
    @Volatile private var pendingTest: Ent? = null
    private fun setClock(ctx: Context, rc: Int, kind: String, at: Long, extra: Long = 0) {
        val s = Notifier.settings(ctx)
        val audible = (kind == "prayer" || kind == "test") && (s.kv.int("adhan.sound", 0) in 1..2 || s.kv.int("adhan.display", 0) == 1)
        synchronized(plan) { plan[rc] = Ent(rc, kind, at, extra, if (audible && s.kv.bool("adhan.alarmClock", true)) 0 else 1) }
    }
    private fun set(ctx: Context, rc: Int, kind: String, at: Long, extra: Long = 0, wake: Boolean = true, windowMs: Long = 0L) {
        synchronized(plan) { plan[rc] = Ent(rc, kind, at, extra, if (!wake) 3 else 2) }
    }
    private fun cancel(ctx: Context, rc: Int) { synchronized(plan) { plan.remove(rc) } }
    private fun enc(l: Collection<Ent>) = l.joinToString(";") { "${it.rc},${it.kind},${it.at},${it.extra},${it.type}" }
    private fun dec(x: String): List<Ent> = x.split(';').mapNotNull { e -> val p = e.split(','); if (p.size < 5) null else try { Ent(p[0].toInt(), p[1], p[2].toLong(), p[3].toLong(), p[4].toInt()) } catch (_: Throwable) { null } }
    private fun piNext(ctx: Context, rc: Int, at: Long) = PendingIntent.getBroadcast(ctx, rc, Intent(ctx, AlertReceiver::class.java).setAction(ACTION).putExtra("kind", "plan").putExtra("at", at),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    /** Keys («kind@at») of entries already delivered in the last day; a re-plan never puts them back (no double adhan). */
    private fun firedKeys(sp: android.content.SharedPreferences, now: Long): MutableSet<String> =
        (sp.getString("alarm.fired", "") ?: "").split(';').filter { it.isNotEmpty() && (it.substringAfter('@').toLongOrNull() ?: 0L) > now - 86_400_000L }.toMutableSet()
    /** Registers the wake-ups (strong, informational, quiet) for the current [plan]; persists the plan for the receiver. */
    private fun commit(ctx: Context) = synchronized(planLock) {
        val am = ctx.getSystemService(AlarmManager::class.java); val now = System.currentTimeMillis()
        DirectBootAdhan.cancel(ctx)   // review 1-H2: the full plan is back (credential storage readable) → no locked-boot alarm
        val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE)
        if (!sp.getBoolean("alarm.v122", false)) { for (rc in LEGACY_RC) try { am.cancel(pi(ctx, rc, "", 0)) } catch (_: Throwable) {}; sp.edit().putBoolean("alarm.v122", true).apply() }
        val fired = firedKeys(sp, now)
        val keep = dec(sp.getString("alarm.plan", "") ?: "").filter { it.kind == "test" && it.at > now }   // a pending test alarm survives a re-plan
        val planned = synchronized(plan) { plan.values.filter { it.at > now - DUE_TOLERANCE_MS }.toList() }
        val all = (planned + keep.filter { k -> planned.none { it.kind == "test" } && k.rc !in planned.map { it.rc } })
            .filter { "${it.kind}@${it.at}" !in fired }
        val e = sp.edit().putString("alarm.plan", enc(all))
        // review N4: the diagnostics page reads the next adhan / pre-adhan time per kind
        e.putLong("diag.alarm.prayer", all.firstOrNull { it.kind == "prayer" }?.at ?: 0L).putLong("diag.alarm.prayer_pre", all.firstOrNull { it.kind == "prayer_pre" }?.at ?: 0L)
        fun register(rc: Int, ent: Ent?, strong: Boolean) {
            if (ent == null) { try { am.cancel(piNext(ctx, rc, 0)) } catch (_: Throwable) {}; return }
            val p = piNext(ctx, rc, ent.at)
            try { when {
                strong && ent.type == 0 -> am.setAlarmClock(AlarmManager.AlarmClockInfo(ent.at, PendingIntent.getActivity(ctx, 90 + RC_NEXT, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)), p)
                strong -> if (Notifier.canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ent.at, p) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ent.at, p)
                // v13.1 battery: informational alerts (planetary hour, Scorpio, daily sa'd / occasion) never wake the phone — they are
                // delivered at its next wake (screen on / any other wakeup); only adhan / user alarms are waking exact alarms
                else -> am.setAndAllowWhileIdle(AlarmManager.RTC, ent.at, p) }
            } catch (t: Throwable) { Log.w(NjApp.TAG, "alarm $rc", t); try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ent.at, p) } catch (_: Throwable) {} }
        }
        // strong class: the earliest alarm-clock/exact entry; an alarm-clock entry due at the same moment upgrades it
        val strong = all.filter { it.type <= 1 }.minWithOrNull(compareBy<Ent>({ it.at }, { it.type }))
        register(RC_NEXT, strong, true)
        val idle = all.filter { it.type == 2 && (strong == null || it.at < strong.at - DUE_TOLERANCE_MS) }.minByOrNull { it.at }
        register(RC_IDLE, idle, false)
        val wake = listOfNotNull(strong, idle).minByOrNull { it.at }
        if (wake != null) e.putLong("diag.alarm.next", wake.at).putString("diag.alarm.nextKind", wake.kind)
        e.apply()
        val quiet = all.filter { it.type == 3 && (wake == null || it.at < wake.at - BATCH_MS) }.minByOrNull { it.at }
        if (quiet == null) am.cancel(piNext(ctx, RC_QUIET, 0)) else try { am.set(AlarmManager.RTC, quiet.at, piNext(ctx, RC_QUIET, quiet.at)) } catch (_: Throwable) {}
    }
    /** Called by the receiver for a plan alarm: the kinds due now (never early), earliest first, each fired exactly once. */
    fun due(ctx: Context): List<Triple<String, Long, Long>> = synchronized(planLock) {
        val sp = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE); val now = System.currentTimeMillis()
        val l = dec(sp.getString("alarm.plan", "") ?: "")
        val fired = firedKeys(sp, now)
        val d = l.filter { it.at <= now + DUE_TOLERANCE_MS }.sortedBy { it.at }
        if (d.isNotEmpty()) {
            val fresh = d.filter { fired.add("${it.kind}@${it.at}") }
            synchronized(plan) { for (x in d) if (plan[x.rc]?.at == x.at) plan.remove(x.rc) }
            if (d.any { it.kind == "test" }) pendingTest = null
            sp.edit().putString("alarm.plan", enc(l - d.toSet())).putString("alarm.fired", fired.joinToString(";")).commit()
            return fresh.map { Triple(it.kind, it.at, it.extra) }
        }
        emptyList()
    }
    fun fmt(ms: Long): String { val t = Instant.ofEpochMilli(ms).atZone(zone); return Fa.time(t.hour, t.minute) }
    fun fmtDay(ms: Long): String {
        val t = Instant.ofEpochMilli(ms).atZone(zone)
        val j = ir.nojum.calendar.cal.Jalali.fromJdn(CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth))
        return "${Fa.weekdays[CalMath.weekdaySat0(j.jdn)]} ${Fa.d(j.day)} ${Fa.months[j.month - 1]} ساعت ${fmt(ms)}"
    }

    /** Plans every alarm from now. Call off the UI thread (it searches ephemerides). */
    fun scheduleAll(ctx: Context) {
        NjApp.warmUpBlocking(ctx)
        synchronized(planLock) { scheduleAllLocked(ctx) }
    }
    private fun scheduleAllLocked(ctx: Context) {
        val s = Notifier.prefs(ctx); val now = System.currentTimeMillis(); zone(s)
        // review N3: start from an empty plan, so an entry whose planner failed this time is not fired from stale data
        synchronized(plan) { plan.clear(); pendingTest?.let { if (it.at > now) plan[it.rc] = it else pendingTest = null } }
        // ---- planetary hour boundary (also keeps the ongoing notification's hour current)
        if ((s.ongoingNotification && s.notifShowHour) || s.kv.int("icon.mode", 0) == 1 || s.hourAlertSaad || s.hourAlertNahs || s.hourAlertMixed) {
            val next = try { Real.planetaryHours(now, s.lat.toDouble(), s.lon.toDouble(), zone).firstOrNull { it.start > now + 1000 } } catch (t: Throwable) { Log.w(NjApp.TAG, "hours", t); null }
            if (next != null) set(ctx, RC_HOUR, "hour", next.start, 0, wake = s.hourAlertSaad || s.hourAlertNahs || s.hourAlertMixed) else cancel(ctx, RC_HOUR)
        } else cancel(ctx, RC_HOUR)
        // ---- moon in Scorpio
        if (s.qamarAlerts) try {
            val m = mode(s)
            val cur = MoonInScorpio.current(now, m)
            val nxt = MoonInScorpio.next(now, m)
            val lead = s.scorpioLeadMin.coerceIn(0, 24 * 60) * 60_000L
            if (lead > 0 && nxt.startMs - lead > now) set(ctx, RC_SC_PRE, "sc_pre", nxt.startMs - lead, nxt.endMs) else cancel(ctx, RC_SC_PRE)
            if (nxt.startMs > now) set(ctx, RC_SC_START, "sc_start", nxt.startMs, nxt.endMs)
            val end = cur?.endMs ?: nxt.endMs
            if (s.scorpioEndAlert && end > now) set(ctx, RC_SC_END, "sc_end", end) else cancel(ctx, RC_SC_END)
            ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).edit().putLong("sc.nextStart", nxt.startMs).putLong("sc.nextEnd", nxt.endMs).apply()
        } catch (t: Throwable) { Log.e(NjApp.TAG, "scorpio", t) }
        else { cancel(ctx, RC_SC_PRE); cancel(ctx, RC_SC_START); cancel(ctx, RC_SC_END) }
        // ---- prayer: every enabled time + its pre-alert; one alarm for the earliest, re-planned after it fires
        if (s.prayerAlerts) try {
            var best: Triple<String, Long, Long>? = null
            for ((p, t) in PrayerPlan.times(s, now)) {
                if (PrayerPlan.enabled(s, p) && t > now + 1000 && (best == null || t < best.second)) best = Triple("prayer", t, p.ordinal.toLong())
                val pre = PrayerPlan.pre(s, p)
                if (pre > 0 && (PrayerPlan.enabled(s, p) || s.kv.bool("adhan.preAlone", false)) && t - pre * 60_000L > now + 1000 && (best == null || t - pre * 60_000L < best.second))
                    best = Triple("prayer_pre", t - pre * 60_000L, p.ordinal * 10_000L + pre)
            }
            best?.let { setClock(ctx, RC_PRAYER, it.first, it.second, it.third) } ?: cancel(ctx, RC_PRAYER)
            // review 1-H2: the next adhans (same title/text as [fire]) mirrored to device-protected storage for a locked reboot
            if (NotifTypes.on(s.kv, "adhan")) {
                val main = setOf(PrayerTime.FAJR, PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA)
                val l = PrayerPlan.times(s, now).filter { (p, t) -> t > now && PrayerPlan.enabled(s, p) }.map { (p, t) ->
                    val title = if (p in main) "اذان ${p.titleFa.removePrefix("اذان ")} ${fmt(t)}" else "${p.titleFa} ${fmt(t)}"
                    DirectBootAdhan.E(t, title, "به افق ${s.placeName}") }   // 13.2.2: same non-repeating body as the live adhan
                DirectBootAdhan.mirror(ctx, l, s.kv.int("adhan.sound", 0), s.kv.int("adhan.display", 0), s.kv.int("adhan.volume", 100), s.kv.str("adhan.file", ""))
            } else DirectBootAdhan.mirror(ctx, emptyList(), 0, 0, 100, "")
        } catch (t: Throwable) { Log.e(NjApp.TAG, "prayer", t) }
        else cancel(ctx, RC_PRAYER)
        // ---- personal reminders (birthdays / countdowns): checked at 09:00 local each day
        try {
            val z9 = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), zone(s)).toLocalDate().atTime(NotifTypes.at(s.kv, "reminder") / 60, NotifTypes.at(s.kv, "reminder") % 60).atZone(zone(s)).toInstant().toEpochMilli()
            val at = if (z9 > now + 1000) z9 else z9 + 86_400_000L
            if (Personal.items(s.kv).any { it.remind }) setClock(ctx, RC_PERSONAL, "personal", at) else cancel(ctx, RC_PERSONAL)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "personal", t) }
        // ---- v12: to-do reminders (todo.items lines «text|done|dueMs»): the earliest future due time
        try {
            var tl = ir.nojum.calendar.gfx.data.Todo12.parse(s.kv.str("todo.items", ""))
            if (tl.any { it.repeat.isNotEmpty() && it.due in 1..now }) { tl = ir.nojum.calendar.gfx.data.Todo12.advance(tl, now, zone(s), s.lat.toDouble(), s.lon.toDouble()); s.kv.put("todo.items", ir.nojum.calendar.gfx.data.Todo12.format(tl)) }
            val due = tl.filter { !it.done && it.due > now + 1000 }.minOfOrNull { it.due }
            if (due != null) setClock(ctx, RC_TODO, "todo", due) else cancel(ctx, RC_TODO)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "todo", t) }
        // ---- v12.0.6: snoozed reminders (notification action)
        planSnooze(ctx, s)
        // ---- v12.0.6: «تاریخ و اذان» clock-widget style highlights the next prayer → one NON-waking refresh at the next prayer time
        try { val ids = android.appwidget.AppWidgetManager.getInstance(ctx).getAppWidgetIds(android.content.ComponentName(ctx, W12Clock::class.java))
            val need = ids.any { id -> ir.nojum.calendar.gfx.ui.WClock12.style(Settings(WidgetKV(s.kv, id))) == 5  } ||
                listOf(W13Simple2::class.java, W13Simple4::class.java).any { android.appwidget.AppWidgetManager.getInstance(ctx).getAppWidgetIds(android.content.ComponentName(ctx, it)).isNotEmpty() }   // «حالت ساده» widgets show the next adhan
            val z = zone(s); val t = ir.nojum.calendar.gfx.data.Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), z.id)
            val d0 = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), z).toLocalDate().atStartOfDay(z).toInstant().toEpochMilli()
            val nx = t.prayer.map { d0 + it.minutesOfDay * 60_000L + 30_000L }.filter { it > now }.minOrNull()
            if (need && nx != null) set(ctx, RC_WPRAY, "wrefresh", nx, 0, wake = false) else cancel(ctx, RC_WPRAY)
        } catch (t: Throwable) { Log.w(NjApp.TAG, "wpray", t) }
        // ---- v12.0.3: daily notifications at the user's time (sa'd/nahs of the day, today's occasions) + صلوات خاصه
        for ((t, rc) in listOf("saad" to RC_SAAD, "occasion" to RC_OCC)) try {
            if (NotifTypes.on(s.kv, t)) { val m = NotifTypes.at(s.kv, t); val d0 = ir.nojum.calendar.core.AppTime.localDateTime(System.currentTimeMillis(), zone(s)).toLocalDate().atTime(m / 60, m % 60).atZone(zone(s)).toInstant().toEpochMilli()
                set(ctx, rc, t, if (d0 > now + 1000) d0 else d0 + 86_400_000L, windowMs = 5 * 60_000L) } else cancel(ctx, rc)
        } catch (e: Throwable) { Log.w(NjApp.TAG, t, e) }
        try { Salawat.next(s, now)?.let { (at, slot) -> setClock(ctx, RC_SAL, "salawat", at, slot.toLong()) } ?: cancel(ctx, RC_SAL) } catch (e: Throwable) { Log.w(NjApp.TAG, "salawat", e) }
        // ---- v12.0.5: eclipse visible here → Salat al-Ayat alert at its local start (Shari.eclipses, cached per place and day)
        try { val e = if (NotifTypes.on(s.kv, "ayat")) nextAyat(s, now) else null
            if (e != null) setClock(ctx, RC_AYAT, "ayat", maxOf(e.startMs, now + 5_000L), e.endMs) else cancel(ctx, RC_AYAT) } catch (e: Throwable) { Log.w(NjApp.TAG, "ayat", e) }
        // ---- review 1-H1: astronomical alerts (Settings › تنظیمات نجوم علمی › اعلان‌های نجومی): one informational, Doze-batched entry
        try { val nx = if (AstroAlerts.anyOn(s)) AstroAlerts.next(s, now) else null
            if (nx != null) set(ctx, RC_ASTRO, "astro", nx.first, nx.second.ms) else cancel(ctx, RC_ASTRO) } catch (e: Throwable) { Log.w(NjApp.TAG, "astro plan", e) }
        commit(ctx)
    }
    private const val RC_ASTRO = 59; private const val ID_ASTRO = 110   // review M6: was 109 = ID_PREADHAN (a moon/eclipse alert erased a pre-adhan reminder)
    private var ayatKey = ""; private var ayatList: List<ir.nojum.calendar.gfx.data.Shari.Ecl> = emptyList()
    private fun nextAyat(s: Settings, now: Long): ir.nojum.calendar.gfx.data.Shari.Ecl? {
        val key = "${s.lat}|${s.lon}|${now / 86_400_000L}"
        if (key != ayatKey) { ayatList = ir.nojum.calendar.gfx.data.Shari.eclipses(now - 6 * 3_600_000L, ir.nojum.calendar.astro.Observer(s.lat.toDouble(), s.lon.toDouble()), 2); ayatKey = key }
        return ayatList.firstOrNull { it.ayat && it.endMs > now }
    }

    /** v12 «آزمایش»: a real alarm through the exact same path as the adhan, [secs] from now. */
    fun scheduleTest(ctx: Context, secs: Int) { val at = System.currentTimeMillis() + secs * 1000L
        setClock(ctx, RC_TEST, "test", at, PrayerTime.DHUHR.ordinal.toLong()); pendingTest = synchronized(plan) { plan[RC_TEST] }
        Thread { try { scheduleAll(ctx) } catch (t: Throwable) { Log.w(NjApp.TAG, "test plan", t) } }.start() }

    /** Legacy entry (kept for callers outside Alerts): a plain message of type [type]. */
    fun post(ctx: Context, id: Int, channel: String, title: String, text: String, big: String = text, type: String = "reminder") {
        val ls = big.split('\n').filter { it.isNotBlank() }; val src = ls.lastOrNull()?.takeIf { it.startsWith("تفسیر سنتی") || it.startsWith("منبع") }
        postT(ctx, id, NotifTypes.Msg(type, title, NotifTypes.type(type).title, "", (if (src != null) ls.dropLast(1) else ls).joinToString("\n"), "", src ?: "", System.currentTimeMillis()), channel)
    }
    /** v12.0.3: every Nojum alert goes through here — per-type channel (sound), lock-screen visibility, the clean graphical layout
     *  (NText.alert), the day-number small icon, setOnlyAlertOnce, a stable id/group/sort key per type (never re-ranks the date card). */
    fun postT(ctx: Context, id: Int, m: NotifTypes.Msg, channel: String? = null, key: String = "") {
        if (!Notifier.notifAllowed(ctx)) return
        val s = Notifier.settings(ctx); val kv = s.kv
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ch = channel ?: Notifier.alertChannel(ctx, m.type, NotifTypes.sound(kv, m.type))
        val open = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val jd = try { val z = zone(s); val t = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(z); ir.nojum.calendar.cal.Jalali.fromJdn(CalMath.gregorianToJdn(t.year, t.monthValue, t.dayOfMonth)).day } catch (_: Throwable) { 1 }
        val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, ch) else @Suppress("DEPRECATION") Notification.Builder(ctx))
            .setSmallIcon(Notifier.appIcon(ctx))   /* #104 */.setContentTitle(NFont.dig(kv, m.title)).setContentText(NFont.dig(kv, m.body))
            .setAutoCancel(true).setContentIntent(open).setColor(NotifTypes.accent(s.kv, m.type)).setShowWhen(false).setWhen(0L)   /* #108: One UI still drew `when` («08:00», Latin) in the header despite showWhen=false; when=0 → no header time (AOSP/One UI showsTime() needs when≠0) and ranking falls back to the post time */   /* #103: SystemUI draws `when` in the system font + Latin digits; the time is in our bitmap */   /* v12.0.11 (bug 36): never a future time in the header */
            .setOnlyAlertOnce(true).setGroup(GROUP).setSortKey("5nojum.${m.type}")
            .setVisibility(if (NotifTypes.lock(kv, m.type)) Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_SECRET)
        if (m.type == "adhan" || m.type == "preadhan" || m.type == "salawat") b.setCategory(Notification.CATEGORY_REMINDER)
        try { NFont.scope(ctx) { NText.alert(ctx, s, b, m) } } catch (t: Throwable) { Log.w(NjApp.TAG, "alert layout", t); b.setStyle(Notification.BigTextStyle().bigText(m.body)) }
        // v12.0.6: notification-action snooze for reminders/to-dos («۱۰ دقیقه بعد» · «۱ ساعت بعد» · «انجام شد» for one-off to-dos)
        if (m.type == "reminder" && Build.VERSION.SDK_INT >= 23) try {
            fun act(rq: Int, label: String, extra: Intent.() -> Unit): Notification.Action {
                val i = Intent(ctx, AlertReceiver::class.java).setAction(ACTION_ACT).putExtra("nid", id).putExtra("key", key)
                    .putExtra("m", arrayOf(m.type, m.title, m.kind, m.range, m.body, m.trad, m.src, m.place)).apply(extra)
                val pi = PendingIntent.getBroadcast(ctx, 3000 + (id % 500) * 4 + rq, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                return Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(ctx, android.R.drawable.ic_popup_reminder), label, pi).build()
            }
            val mins = snoozeMinutes(kv)
            b.addAction(act(0, snoozeLabel(mins[0])) { putExtra("act", "snooze").putExtra("min", mins[0]) })
            b.addAction(act(1, snoozeLabel(mins[1])) { putExtra("act", "snooze").putExtra("min", mins[1]) })
            if (key.startsWith("todo:")) b.addAction(act(2, "انجام شد") { putExtra("act", "done") })
        } catch (t: Throwable) { Log.w(NjApp.TAG, "snooze actions", t) }
        nm.notify(id, b.build())
        summary(ctx, ch, jd)
        try { remember(ctx, id, m, channel, key) } catch (_: Throwable) {}
    }
    // ------------------------------------------------------------------ 13.2.2: live alerts follow a system day/night (or scheme) change
    /** The last message posted under each alert id («live.<id>» = channel|key|fields, %-escaped), so a mode change can re-post it. */
    private fun live(ctx: Context) = ctx.getSharedPreferences("nojum_live", Context.MODE_PRIVATE)
    private fun remember(ctx: Context, id: Int, m: NotifTypes.Msg, channel: String?, key: String) {
        live(ctx).edit().putString("live.$id", (listOf(channel ?: "", key, m.atMs.toString()) + listOf(m.type, m.title, m.kind, m.range, m.body, m.trad, m.src, m.place)).joinToString("|") { e(it) }).apply()
    }
    /** Re-posts every Nojum alert still in the shade with the same content, for the current mode and scheme (setOnlyAlertOnce: silent).
     *  Alerts the user already dismissed are forgotten. Called by Notifier.refreshAll on «uimode» / «settings». */
    fun repostLive(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val active = try { nm.activeNotifications.map { it.id }.toSet() } catch (_: Throwable) { return }
        val sp = live(ctx); val ed = sp.edit()
        for ((k, v) in sp.all) { val id = k.removePrefix("live.").toIntOrNull() ?: continue
            if (id !in active) { ed.remove(k); continue }
            val f = (v as? String)?.split('|')?.map { u(it) } ?: continue
            if (f.size < 11) { ed.remove(k); continue }
            try { postT(ctx, id, NotifTypes.Msg(f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[2].toLongOrNull() ?: 0L, f[10]), f[0].ifEmpty { null }, f[1]) } catch (t: Throwable) { Log.w(NjApp.TAG, "repost $id", t) }
        }
        ed.apply()
    }
    /** v12.0.11: all alerts share ONE group with a real summary (Android 16 force-groups groups without a summary and used to swallow
     *  the date card into a «Nojum Calendar · 2» bubble). The date notification itself has no group at all. */
    const val GROUP = "nojum.alerts"; const val ID_SUMMARY = 9000
    fun summary(ctx: Context, ch: String, jd: Int) { try {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, ch) else @Suppress("DEPRECATION") Notification.Builder(ctx))
            .setSmallIcon(Notifier.appIcon(ctx))   /* #104 */.setContentTitle("هشدارهای تقویم نجومی").setGroup(GROUP).setGroupSummary(true).setAutoCancel(true)
            .setOnlyAlertOnce(true).setShowWhen(false).setWhen(0L).setSortKey("5nojum.summary")   /* #108 */
        NFont.plain(ctx, b, "هشدارهای تقویم نجومی", "")
        if (Build.VERSION.SDK_INT >= 26) b.setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN)
        nm.notify(ID_SUMMARY, b.build()) } catch (t: Throwable) { Log.w(NjApp.TAG, "alert summary", t) } }
    /** v12.0.6 snooze lengths (KV «snooze.min» = "a,b", default 10 and 60 minutes). */
    fun snoozeMinutes(kv: ir.nojum.calendar.gfx.ui.KV): IntArray { val p = kv.str("snooze.min", "10,60").split(',').mapNotNull { it.trim().toIntOrNull()?.coerceIn(1, 24 * 60) }
        return intArrayOf(p.getOrElse(0) { 10 }, p.getOrElse(1) { 60 }) }
    fun snoozeLabel(min: Int): String = if (min % 60 == 0) "${Fa.d(min / 60)} ساعت بعد" else "${Fa.d(min)} دقیقه بعد"
    /** Snoozed alerts: KV «snooze.items», one per line «atMs|nid|key|f0..f7» (fields %-escaped). Survives reboot (re-planned in [plan]). */
    private fun e(x: String) = x.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A")
    private fun u(x: String) = x.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
    class Snz(val at: Long, val nid: Int, val key: String, val f: List<String>)
    fun snoozes(kv: ir.nojum.calendar.gfx.ui.KV): List<Snz> = ir.nojum.calendar.gfx.ui.Notif13.snoozes(kv).map { Snz(it.at, it.nid, it.key, it.f) }
    private fun saveSnoozes(kv: ir.nojum.calendar.gfx.ui.KV, l: List<Snz>) = kv.put("snooze.items", l.joinToString("\n") { z -> (listOf(z.at.toString(), z.nid.toString(), e(z.key)) + z.f.map { e(it) }).joinToString("|") })
    /** Handles a tap on a notification action (runs in the receiver; no ephemerides needed). */
    fun onAction(ctx: Context, it: Intent) {
        val s = Notifier.prefs(ctx); val nid = it.getIntExtra("nid", 0); val key = it.getStringExtra("key") ?: ""
        try { ctx.getSystemService(NotificationManager::class.java).cancel(nid) } catch (_: Throwable) {}
        when (it.getStringExtra("act")) {
            "snooze" -> { val f = (it.getStringArrayExtra("m") ?: return).toList().let { l -> l + List(maxOf(0, 8 - l.size)) { "" } }
                val at = System.currentTimeMillis() + it.getIntExtra("min", 10) * 60_000L
                saveSnoozes(s.kv, snoozes(s.kv).filter { z -> z.nid != nid } + Snz(at, nid, key, f.take(8))) }
            "done" -> if (key.startsWith("todo:")) { val c = key.removePrefix("todo:").toLongOrNull() ?: return
                val l = ir.nojum.calendar.gfx.data.Todo12.parse(s.kv.str("todo.items", ""))
                s.kv.put("todo.items", ir.nojum.calendar.gfx.data.Todo12.format(l.map { t -> if (t.created == c && t.repeat.isEmpty()) t.copy(done = true) else t })) }
        }
        scheduleAll(ctx)   // v12.2: the whole plan is re-committed (one alarm)
    }
    private fun planSnooze(ctx: Context, s: Settings) { val now = System.currentTimeMillis()
        try { val z = snoozes(s.kv).minOfOrNull { it.at }
            if (z != null) setClock(ctx, RC_SNOOZE, "snooze", maxOf(z, now + 2_000L)) else cancel(ctx, RC_SNOOZE) } catch (t: Throwable) { Log.w(NjApp.TAG, "snooze", t) } }

    /** Handles one fired alarm, then re-plans. */
    fun fire(ctx: Context, kind: String, at: Long, x: Long) {
        val s = Notifier.prefs(ctx); val now = System.currentTimeMillis(); zone(s)
        try { Notifier.channels(ctx) } catch (_: Throwable) {}
        val late = now - at > 30 * 60_000L   // device was asleep/off far past the moment: don't post stale alerts
        val modeFa = if (s.scorpioMode == 1) "صورت فلکی" else "برج"
        when (kind) {
            // v12 format: «قمر در عقرب | پنجشنبه ۲۸ آبان | ساعت ۱۰:۲۰ تا شنبه ۱۴:۰۵ | از … پرهیز شود» + تفسیر سنتی
            // v12.0.3: every branch builds a NotifTypes.Msg (fields row · title · range · plain body · «تفسیر سنتی» tag) → postT
            "sc_pre", "sc_start" -> if (!late && NotifTypes.on(s.kv, "qamar")) { val start = if (kind == "sc_pre") at + s.scorpioLeadMin * 60_000L else at
                postT(ctx, ID_SC, NotifTypes.msgQamar(kind == "sc_pre", "از ${fmtDay(start)} تا ${fmtDay(x)}", s.scorpioMode == 1, start)) }
            "sc_end" -> if (!late && NotifTypes.on(s.kv, "qamar")) postT(ctx, ID_SC, NotifTypes.msgQamarEnd(fmtDay(at), at))
            "hour" -> if (!late && NotifTypes.on(s.kv, "hour")) try {
                val h = Real.planetaryHours(at + 5000, s.lat.toDouble(), s.lon.toDouble(), zone).firstOrNull { at + 5000 in it.start until it.end }
                if (h != null) {
                    // v12.2: alerts choose hours by planet (Venus/Jupiter, Saturn/Mars, others) and carry no unsourced «سعد/نحس» text.
                    val ok = when (h.planet) { ir.nojum.calendar.ikh.Body.VENUS, ir.nojum.calendar.ikh.Body.JUPITER -> s.hourAlertSaad; ir.nojum.calendar.ikh.Body.SATURN, ir.nojum.calendar.ikh.Body.MARS -> s.hourAlertNahs; else -> s.hourAlertMixed }
                    if (ok) postT(ctx, ID_HOUR, NotifTypes.msgHour(h.planet.fa, fmt(h.start), fmt(h.end), h.isDay, h.start))   // 13.2.2: one concise line, no constant method text
                }
            } catch (t: Throwable) { Log.w(NjApp.TAG, "hour alert", t) }
            "saad" -> if (!late && NotifTypes.on(s.kv, "saad")) try {
                val t = ir.nojum.calendar.gfx.data.Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), zone.id)
                postT(ctx, ID_SAAD, NotifTypes.msgSaad(t.saadNahsFa, ir.nojum.calendar.gfx.ui.Fa.d(t.hijri.d), at))
            } catch (t: Throwable) { Log.w(NjApp.TAG, "saad", t) }
            "occasion" -> if (!late && NotifTypes.on(s.kv, "occasion")) try {
                val t = ir.nojum.calendar.gfx.data.Providers.today.today(now, s.lat.toDouble(), s.lon.toDouble(), zone.id)
                val ev = t.occasions.filter { it.kind != 3 }
                if (ev.isNotEmpty()) postT(ctx, ID_OCC, NotifTypes.msgOccasions(ev.map { it.title to it.holiday }, at))
            } catch (t: Throwable) { Log.w(NjApp.TAG, "occasion", t) }
            "snooze" -> try { val l = snoozes(s.kv); val (due, rest) = l.partition { it.at <= now + 60_000L }
                saveSnoozes(s.kv, rest)
                for (z in due) postT(ctx, z.nid, NotifTypes.Msg(z.f[0], z.f[1], z.f[2], z.f[3], z.f[4], z.f[5], z.f[6], z.at, z.f[7]), null, z.key)
            } catch (t: Throwable) { Log.w(NjApp.TAG, "snooze fire", t) }
            "salawat" -> if (!late) Salawat.fire(ctx, s, at, x.toInt())
            "astro" -> if (!late || System.currentTimeMillis() < x + 30 * 60_000L) try {   // review 1-H1
                val e = AstroAlerts.upcoming(s, at - 2 * 3_600_000L - AstroAlerts.leadMs(s)).firstOrNull { it.ms == x }
                if (e != null && AstroAlerts.on(s, e.key)) { val (t, b) = AstroAlerts.message(s, e)
                    postT(ctx, ID_ASTRO, NotifTypes.msgAstro(t, b, s.placeName, at), null, "astro") }   // 13.2.2: the horizon once
            } catch (t: Throwable) { Log.w(NjApp.TAG, "astro fire", t) }
            "ayat" -> if (NotifTypes.on(s.kv, "ayat") && System.currentTimeMillis() < x) try { val e = nextAyat(s, at - 60_000L)
                if (e != null) postT(ctx, ID_AYAT, NotifTypes.msgAyat(e.title, fmt(e.startMs), fmt(e.endMs), fmt(e.maxMs), at)) } catch (t: Throwable) { Log.w(NjApp.TAG, "ayat", t) }
            "prayer" -> if (!late && NotifTypes.on(s.kv, "adhan")) { val p = PrayerTime.values().getOrNull(x.toInt()); if (p != null) {
                val mode = s.kv.int("adhan.sound", 0)   // 0 notification tone, 1 alarm tone (played), 2 user's adhan file, 3 vibrate only
                val isAdhan = p == PrayerTime.FAJR || p == PrayerTime.DHUHR || p == PrayerTime.ASR || p == PrayerTime.MAGHRIB || p == PrayerTime.ISHA
                val title = if (isAdhan) "اذان ${p.titleFa.removePrefix("اذان ")} ${fmt(at)}" else "${p.titleFa} ${fmt(at)}"   // #133: titleFa already starts with «اذان» for صبح/ظهر/مغرب → was «اذان اذان مغرب»   // #98: the actual time in the title
                // 13.2.2 (owner: «تکرار»): the title carries prayer + time, the body only the horizon
                postT(ctx, ID_PRAYER, NotifTypes.msgAdhan(title, s.placeName, at), if (mode == 0) Notifier.CH_PRAYER else Notifier.CH_PRAYER_SILENT)
                if ((mode == 1 || mode == 2) && isAdhan) AdhanService.start(ctx, title, "به افق ${s.placeName}")
                if (isAdhan && s.kv.int("adhan.display", 0) == 1) AdhanActivity.show(ctx, title, "به افق ${s.placeName}",
                    when (p) { PrayerTime.FAJR -> 0; PrayerTime.DHUHR -> 1; PrayerTime.ASR -> 2; PrayerTime.MAGHRIB -> 3; else -> 4 })
                if (mode == 3) vibrate(ctx)
            } }
            "prayer_pre" -> if (!late && NotifTypes.on(s.kv, "preadhan")) { val p = PrayerTime.values().getOrNull((x / 10_000).toInt()); val m = (x % 10_000).toInt()
                if (p != null) postT(ctx, ID_PREADHAN, NotifTypes.msgPreAdhan(Fa.d(m), p.titleFa, fmt(at + m * 60_000L), s.placeName, at)) }
            "todo" -> if (NotifTypes.on(s.kv, "reminder")) try {
                // v12.0.5: Todo12 model (priority, category, subtasks, repeats); repeating tasks move to their next occurrence after posting
                val l = ir.nojum.calendar.gfx.data.Todo12.parse(s.kv.str("todo.items", ""))
                val dueNow = l.filter { !it.done && it.due in (at - 60_000L)..(at + 60_000L) }
                if (!late) for ((k, t) in dueNow.withIndex()) postT(ctx, ID_TODO + k * 10, NotifTypes.Msg("reminder", if (t.prio == 3) "یادآور مهم" else "یادآور کار", "کار",
                    listOfNotNull("سررسید: ${fmtDay(at)}", t.cat.ifEmpty { null }, if (t.repeat.isNotEmpty()) ir.nojum.calendar.gfx.data.Todo12.ruleName(t.repeat) else null).joinToString(" · "),
                    t.text + (if (t.subs.isNotEmpty()) "\n" + t.subs.filter { !it.second }.take(4).joinToString("\n") { "• " + it.first } else ""), "", "", at), null,
                    if (t.repeat.isEmpty()) "todo:${t.created}" else "todor:${t.created}")
                if (l.any { it.repeat.isNotEmpty() && it.due in 1..(at + 60_000L) })
                    s.kv.put("todo.items", ir.nojum.calendar.gfx.data.Todo12.format(ir.nojum.calendar.gfx.data.Todo12.advance(l, at, zone(s), s.lat.toDouble(), s.lon.toDouble())))
            } catch (t: Throwable) { Log.w(NjApp.TAG, "todo fire", t) }
            "test" -> { val title = "آزمایش اذان (${fmt(at)})"
                val mode = s.kv.int("adhan.sound", 0)
                postT(ctx, ID_PRAYER, NotifTypes.Msg("adhan", title, "اذان", "", "هشدار آزمایشی از همان مسیر اذان واقعی رسید.", "", "", at, s.placeName), if (mode == 0) Notifier.CH_PRAYER else Notifier.CH_PRAYER_SILENT)
                if (mode == 1 || mode == 2) AdhanService.start(ctx, title, "پخش آزمایشی")
                if (s.kv.int("adhan.display", 0) == 1) AdhanActivity.show(ctx, title, "به افق ${s.placeName}", 1)
                if (mode == 3) vibrate(ctx) }
            "personal" -> if (!late && NotifTypes.on(s.kv, "reminder")) try {
                val off = ir.nojum.calendar.core.AppTime.offsetSec(zone, now) / 60; val today = CalMath.jdnOfMillis(now, off)
                val lines = ArrayList<String>()
                for (it in Personal.items(s.kv)) { if (!it.remind) continue; val d = Personal.daysLeft(it, today)
                    if (it.kind == 1 && d == 0) lines += "امروز تولد/سالگرد «${it.title}» است (${Fa.d(Personal.age(it, today))} سالگی)"
                    else if (it.kind == 1 && d == 1) lines += "فردا تولد/سالگرد «${it.title}» است"
                    else if (it.kind != 1 && d == 0) lines += "امروز روز «${it.title}» است"
                    else if (it.kind != 1 && (d == 1 || d == 7 || d == 30)) lines += "${Fa.d(d)} روز تا «${it.title}»" }
                if (lines.isNotEmpty()) postT(ctx, ID_PERSONAL, NotifTypes.Msg("reminder", "یادآور روزشمار", "روزشمار", "", lines.joinToString("\n"), "", "", at), null, "personal")
            } catch (t: Throwable) { Log.w(NjApp.TAG, "personal", t) }
        }
    }
}

private fun vibrate(ctx: Context) { try { val v = ctx.getSystemService(android.os.Vibrator::class.java); if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 800), -1)) } catch (_: Throwable) {} }

class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        // review 1-H2: a mirrored adhan while the phone is still locked after a reboot (device-protected data only)
        if (intent.getStringExtra("kind") == DirectBootAdhan.KIND) { val at = intent.getLongExtra("at", 0L); val pr = goAsync()
            Thread { try { DirectBootAdhan.fire(ctx, at) } catch (t: Throwable) { Log.e(NjApp.TAG, "db fire", t) } finally { try { pr.finish() } catch (_: Throwable) {} } }.start(); return }
        if (DirectBootAdhan.locked(ctx)) return   // credential storage is not readable before the first unlock
        // review 1-M2: goAsync first — the plan lock and disk commit inside Alerts.due / scheduleAll never run on the main thread
        val pr = goAsync()
        Thread { try { handle(ctx, intent) } catch (t: Throwable) { Log.e(NjApp.TAG, "alert", t) } finally { try { pr.finish() } catch (_: Throwable) {} } }.start()
    }
    private fun handle(ctx: Context, intent: Intent) {
        if (intent.action == Alerts.ACTION_ACT) { Alerts.onAction(ctx, intent); return }
        val kind0 = intent.getStringExtra("kind") ?: return
        // v12.2: the single plan alarm carries every alert due now; a legacy per-kind alarm (pre-update) still works
        val jobs: List<Triple<String, Long, Long>> = if (kind0 == "plan") Alerts.due(ctx) else listOf(Triple(kind0, intent.getLongExtra("at", 0), intent.getLongExtra("x", 0)))
        if (jobs.isEmpty()) { NjApp.warmUpBlocking(ctx); Alerts.scheduleAll(ctx); return }
        val quickSet = setOf("prayer", "prayer_pre", "test", "todo", "personal", "salawat", "ayat", "snooze")
        // v12: user-facing alerts are posted at once, BEFORE the (slow on a cold process) data warm-up, so a broadcast
        // time-out can never swallow an adhan/reminder; the hour/scorpio alerts need the ephemerides and run after it.
        try { val e = ctx.getSharedPreferences("nojum", Context.MODE_PRIVATE).edit(); for (j in jobs) e.putLong("diag.fired.${j.first}", System.currentTimeMillis()); e.apply() } catch (_: Throwable) {}
        for ((kind, at, x) in jobs) if (kind in quickSet) try { Alerts.fire(ctx, kind, at, x) } catch (t: Throwable) { Log.e(NjApp.TAG, "fire", t) }
        try { NjApp.warmUpBlocking(ctx)
            for ((kind, at, x) in jobs) if (kind !in quickSet) try { Alerts.fire(ctx, kind, at, x) } catch (t: Throwable) { Log.e(NjApp.TAG, "fire", t) }
            // review M4: an hour boundary / widget-only wake refreshes the notification + alarms; widgets only when one shows the hour
            if (jobs.all { it.first == "hour" || it.first == "wrefresh" }) Notifier.refreshHourOnly(ctx)
            else Notifier.refreshAfterAlert(ctx)   // #83: notification + widgets + next alarms only (no icon-alias / job churn every hour)
        } catch (t: Throwable) { Log.e(NjApp.TAG, "alert refresh", t) }
    }
}

/** Material You: Android 12+ system palettes → Theme.dynamicPalette (used when the user enables dynamic colour). */
object DynamicColor {
    /** Re-reads the Material You palette (wallpaper may have changed); returns true if it differs from the current one. */
    fun install(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return try {
            val r = ctx.resources
            fun c(id: Int) = r.getColor(id, null)
            val p = intArrayOf(c(android.R.color.system_accent1_200), c(android.R.color.system_accent3_200),
                c(android.R.color.system_accent1_800), c(android.R.color.system_accent2_800), c(android.R.color.system_accent3_800),
                c(android.R.color.system_neutral1_900), c(android.R.color.system_accent1_100),
                c(android.R.color.system_accent1_600), c(android.R.color.system_accent3_600))   // v12.0.11: tone 600 = accent on LIGHT surfaces (200 is for dark)
            // v13: wallpaper seeds (tone 500 of each system palette) for the M3 scheme generator
            val seeds = intArrayOf(c(android.R.color.system_accent1_500), c(android.R.color.system_accent2_500), c(android.R.color.system_accent3_500),
                c(android.R.color.system_neutral1_500), c(android.R.color.system_neutral2_500))
            val changed = !p.contentEquals(Theme.dynamicPalette) || !seeds.contentEquals(ir.nojum.calendar.gfx.ui.M3.wallpaper)
            Theme.dynamicPalette = p; ir.nojum.calendar.gfx.ui.M3.wallpaper = seeds; changed
        } catch (t: Throwable) { Log.w(NjApp.TAG, "dynamic colour", t); false }
    }
}

/** #133: «… (… (…)) …» → «… (…، …) …» — an inner pair inside parentheses becomes a comma clause (hour alerts read cleanly). */
fun flatParens(s: String): String {
    val sb = StringBuilder(s.length); var depth = 0
    for (ch in s) when (ch) {
        '(' -> { if (depth == 0) sb.append(ch) else { while (sb.isNotEmpty() && sb.last() == ' ') sb.setLength(sb.length - 1); sb.append("، ") }; depth++ }
        ')' -> { depth = (depth - 1).coerceAtLeast(0); if (depth == 0) sb.append(ch) }
        else -> sb.append(ch)
    }
    return sb.toString()
}
