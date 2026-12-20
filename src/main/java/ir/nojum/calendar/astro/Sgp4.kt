package ir.nojum.calendar.astro

import kotlin.math.*

/**
 * v12.1 (G197, G198, G268, R11, M18): SGP4 propagator for NEAR-EARTH orbits (period < 225 min — ISS, Hubble, Tiangong, Starlink…)
 * after Vallado, Crawford, Hujsak & Kelso, «Revisiting Spacetrack Report #3» (AIAA 2006-6753), WGS-72 constants.
 * Deep-space (SDP4) objects are rejected. Output: TEME position (km) and velocity (km/s).
 * Accuracy is limited by the TLE itself (≈1 km at epoch, growing a few km/day) — the UI shows the TLE age.
 */
class Tle(val name: String, val line1: String, val line2: String) {
    val satnum = line1.substring(2, 7).trim().toInt()
    val epochYear: Int = line1.substring(18, 20).trim().toInt().let { if (it < 57) 2000 + it else 1900 + it }
    val epochDay = line1.substring(20, 32).trim().toDouble()
    val bstar: Double = parseExp(line1.substring(53, 61))
    val inclo = line2.substring(8, 16).trim().toDouble()
    val nodeo = line2.substring(17, 25).trim().toDouble()
    val ecco = ("0." + line2.substring(26, 33).trim()).toDouble()
    val argpo = line2.substring(34, 42).trim().toDouble()
    val mo = line2.substring(43, 51).trim().toDouble()
    val noRevDay = line2.substring(52, 63).trim().toDouble()
    /** Epoch as UTC ms. */
    val epochMs: Long get() = java.time.LocalDate.of(epochYear, 1, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() + ((epochDay - 1) * 86_400_000.0).roundToLong()
    companion object {
        fun parseExp(s0: String): Double { val s = s0.trim(); if (s.isEmpty()) return 0.0
            val sign = if (s[0] == '-') -1.0 else 1.0; val body = s.trimStart('-', '+')
            val i = body.indexOfAny(charArrayOf('-', '+'), 1); if (i < 0) return sign * ("0." + body).toDouble()
            return sign * ("0." + body.substring(0, i)).toDouble() * 10.0.pow(body.substring(i).toInt()) }
        /** Parse a 2- or 3-line TLE text block into records. */
        fun parse(text: String): List<Tle> { val l = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }; val out = ArrayList<Tle>(); var i = 0
            while (i < l.size) { if (l[i].startsWith("1 ") && i + 1 < l.size && l[i + 1].startsWith("2 ")) { out += Tle("", l[i], l[i + 1]); i += 2 }
                else if (i + 2 < l.size && l[i + 1].startsWith("1 ") && l[i + 2].startsWith("2 ")) { out += Tle(l[i].trim(), l[i + 1], l[i + 2]); i += 3 } else i++ }
            return out }
    }
}

class Sgp4(val tle: Tle) {
    private val xke = 0.0743669161; private val j2 = 0.001082616; private val j3 = -0.00000253881; private val j4 = -0.00000165597
    private val re = 6378.135; private val j3oj2 = j3 / j2; private val x2o3 = 2.0 / 3.0
    private val ecco = tle.ecco; private val inclo = Math.toRadians(tle.inclo); private val nodeo = Math.toRadians(tle.nodeo)
    private val argpo = Math.toRadians(tle.argpo); private val mo = Math.toRadians(tle.mo); private val bstar = tle.bstar
    private val noKozai = tle.noRevDay * 2 * PI / 1440.0
    val deepSpace: Boolean
    private var noUnkozai = 0.0; private var isimp = false; private var aycof = 0.0; private var con41 = 0.0; private var cc1 = 0.0; private var cc4 = 0.0
    private var cc5 = 0.0; private var d2 = 0.0; private var d3 = 0.0; private var d4 = 0.0; private var delmo = 0.0; private var eta = 0.0; private var argpdot = 0.0
    private var omgcof = 0.0; private var sinmao = 0.0; private var t2cof = 0.0; private var t3cof = 0.0; private var t4cof = 0.0; private var t5cof = 0.0
    private var x1mth2 = 0.0; private var x7thm1 = 0.0; private var mdot = 0.0; private var nodedot = 0.0; private var xlcof = 0.0; private var xmcof = 0.0; private var nodecf = 0.0

    init {
        val ss = 78.0 / re + 1.0; val qzms2t = ((120.0 - 78.0) / re).pow(4)
        val eccsq = ecco * ecco; val omeosq = 1 - eccsq; val rteosq = sqrt(omeosq); val cosio = cos(inclo); val cosio2 = cosio * cosio
        val ak = (xke / noKozai).pow(x2o3); val d1 = 0.75 * j2 * (3 * cosio2 - 1) / (rteosq * omeosq)
        var del = d1 / (ak * ak); val adel = ak * (1 - del * del - del * (1.0 / 3 + 134 * del * del / 81))
        del = d1 / (adel * adel); noUnkozai = noKozai / (1 + del)
        val ao = (xke / noUnkozai).pow(x2o3); val sinio = sin(inclo); val po = ao * omeosq; val con42 = 1 - 5 * cosio2
        con41 = -con42 - cosio2 - cosio2; val posq = po * po; val rp = ao * (1 - ecco)
        deepSpace = 2 * PI / noUnkozai >= 225.0
        isimp = rp < 220.0 / re + 1.0
        var sfour = ss; var qzms24 = qzms2t; val perige = (rp - 1) * re
        if (perige < 156) { sfour = perige - 78; if (perige < 98) sfour = 20.0; qzms24 = ((120 - sfour) / re).pow(4); sfour = sfour / re + 1 }
        val pinvsq = 1 / posq; val tsi = 1 / (ao - sfour); eta = ao * ecco * tsi; val etasq = eta * eta; val eeta = ecco * eta
        val psisq = abs(1 - etasq); val coef = qzms24 * tsi.pow(4); val coef1 = coef / psisq.pow(3.5)
        val cc2 = coef1 * noUnkozai * (ao * (1 + 1.5 * etasq + eeta * (4 + etasq)) + 0.375 * j2 * tsi / psisq * con41 * (8 + 3 * etasq * (8 + etasq)))
        cc1 = bstar * cc2
        val cc3 = if (ecco > 1e-4) -2 * coef * tsi * j3oj2 * noUnkozai * sinio / ecco else 0.0
        x1mth2 = 1 - cosio2
        cc4 = 2 * noUnkozai * coef1 * ao * omeosq * (eta * (2 + 0.5 * etasq) + ecco * (0.5 + 2 * etasq) - j2 * tsi / (ao * psisq) *
              (-3 * con41 * (1 - 2 * eeta + etasq * (1.5 - 0.5 * eeta)) + 0.75 * x1mth2 * (2 * etasq - eeta * (1 + etasq)) * cos(2 * argpo)))
        cc5 = 2 * coef1 * ao * omeosq * (1 + 2.75 * (etasq + eeta) + eeta * etasq)
        val cosio4 = cosio2 * cosio2; val temp1 = 1.5 * j2 * pinvsq * noUnkozai; val temp2 = 0.5 * temp1 * j2 * pinvsq; val temp3 = -0.46875 * j4 * pinvsq * pinvsq * noUnkozai
        mdot = noUnkozai + 0.5 * temp1 * rteosq * con41 + 0.0625 * temp2 * rteosq * (13 - 78 * cosio2 + 137 * cosio4)
        argpdot = -0.5 * temp1 * con42 + 0.0625 * temp2 * (7 - 114 * cosio2 + 395 * cosio4) + temp3 * (3 - 36 * cosio2 + 49 * cosio4)
        val xhdot1 = -temp1 * cosio
        nodedot = xhdot1 + (0.5 * temp2 * (4 - 19 * cosio2) + 2 * temp3 * (3 - 7 * cosio2)) * cosio
        omgcof = bstar * cc3 * cos(argpo)
        xmcof = if (ecco > 1e-4) -x2o3 * coef * bstar / eeta else 0.0
        nodecf = 3.5 * omeosq * xhdot1 * cc1; t2cof = 1.5 * cc1
        xlcof = if (abs(cosio + 1) > 1.5e-12) -0.25 * j3oj2 * sinio * (3 + 5 * cosio) / (1 + cosio) else -0.25 * j3oj2 * sinio * (3 + 5 * cosio) / 1.5e-12
        aycof = -0.5 * j3oj2 * sinio
        delmo = (1 + eta * cos(mo)).pow(3); sinmao = sin(mo); x7thm1 = 7 * cosio2 - 1
        if (!isimp) {
            val cc1sq = cc1 * cc1; d2 = 4 * ao * tsi * cc1sq; val temp = d2 * tsi * cc1 / 3
            d3 = (17 * ao + sfour) * temp; d4 = 0.5 * temp * ao * tsi * (221 * ao + 31 * sfour) * cc1
            t3cof = d2 + 2 * cc1sq; t4cof = 0.25 * (3 * d3 + cc1 * (12 * d2 + 10 * cc1sq)); t5cof = 0.2 * (3 * d4 + 12 * cc1 * d3 + 6 * d2 * d2 + 15 * cc1sq * (2 * d2 + cc1sq))
        }
    }

    /** Position/velocity (TEME, km, km/s) [tsince] minutes after the TLE epoch; null on decay or deep-space object. */
    fun propagate(tsince: Double): DoubleArray? {
        if (deepSpace) return null
        val xmdf = mo + mdot * tsince; val argpdf = argpo + argpdot * tsince; val nodedf = nodeo + nodedot * tsince
        var argpm = argpdf; var mm = xmdf; val t2 = tsince * tsince; var nodem = nodedf + nodecf * t2
        var tempa = 1 - cc1 * tsince; var tempe = bstar * cc4 * tsince; var templ = t2cof * t2
        if (!isimp) {
            val delomg = omgcof * tsince; val delm = xmcof * ((1 + eta * cos(xmdf)).pow(3) - delmo); val temp = delomg + delm
            mm = xmdf + temp; argpm = argpdf - temp; val t3 = t2 * tsince; val t4 = t3 * tsince
            tempa = tempa - d2 * t2 - d3 * t3 - d4 * t4; tempe += bstar * cc5 * (sin(mm) - sinmao); templ = templ + t3cof * t3 + t4 * (t4cof + tsince * t5cof)
        }
        val nm = noUnkozai; var em = ecco; val inclm = inclo
        if (nm <= 0) return null
        val am = (xke / nm).pow(x2o3) * tempa * tempa; val nmm = xke / am.pow(1.5)
        em -= tempe; if (em >= 1 || em < -0.001) return null; if (em < 1e-6) em = 1e-6
        mm += noUnkozai * templ; var xlm = mm + argpm + nodem
        nodem = AMath.norm2Pi(nodem); argpm %= 2 * PI; xlm %= 2 * PI; mm = AMath.norm2Pi(xlm - argpm - nodem)
        val sinim = sin(inclm); val cosim = cos(inclm)
        val ep = em; val xincp = inclm; val argpp = argpm; val nodep = nodem; val mp = mm; val sinip = sinim; val cosip = cosim
        val axnl = ep * cos(argpp); var temp = 1 / (am * (1 - ep * ep)); val aynl = ep * sin(argpp) + temp * aycof
        val xl = mp + argpp + nodep + temp * xlcof * axnl
        val u = AMath.norm2Pi(xl - nodep); var eo1 = u; var tem5 = 9999.9; var ktr = 1; var sineo1 = 0.0; var coseo1 = 0.0
        while (abs(tem5) >= 1e-12 && ktr <= 10) { sineo1 = sin(eo1); coseo1 = cos(eo1); tem5 = 1 - coseo1 * axnl - sineo1 * aynl
            tem5 = (u - aynl * coseo1 + axnl * sineo1 - eo1) / tem5; if (abs(tem5) >= 0.95) tem5 = if (tem5 > 0) 0.95 else -0.95; eo1 += tem5; ktr++ }
        val ecose = axnl * coseo1 + aynl * sineo1; val esine = axnl * sineo1 - aynl * coseo1; val el2 = axnl * axnl + aynl * aynl
        val pl = am * (1 - el2); if (pl < 0) return null
        val rl = am * (1 - ecose); val rdotl = sqrt(am) * esine / rl; val rvdotl = sqrt(pl) / rl; val betal = sqrt(1 - el2)
        temp = esine / (1 + betal); val sinu = am / rl * (sineo1 - aynl - axnl * temp); val cosu = am / rl * (coseo1 - axnl + aynl * temp)
        var su = atan2(sinu, cosu); val sin2u = (cosu + cosu) * sinu; val cos2u = 1 - 2 * sinu * sinu
        temp = 1 / pl; val temp1 = 0.5 * j2 * temp; val temp2 = temp1 * temp
        val mrt = rl * (1 - 1.5 * temp2 * betal * con41) + 0.5 * temp1 * x1mth2 * cos2u
        su -= 0.25 * temp2 * x7thm1 * sin2u; val xnode = nodep + 1.5 * temp2 * cosip * sin2u; val xinc = xincp + 1.5 * temp2 * cosip * sinip * cos2u
        val mvt = rdotl - nmm * temp1 * x1mth2 * sin2u / xke; val rvdot = rvdotl + nmm * temp1 * (x1mth2 * cos2u + 1.5 * con41) / xke
        val sinsu = sin(su); val cossu = cos(su); val snod = sin(xnode); val cnod = cos(xnode); val sini = sin(xinc); val cosi = cos(xinc)
        val xmx = -snod * cosi; val xmy = cnod * cosi; val ux = xmx * sinsu + cnod * cossu; val uy = xmy * sinsu + snod * cossu; val uz = sini * sinsu
        val vx = xmx * cossu - cnod * sinsu; val vy = xmy * cossu - snod * sinsu; val vz = sini * cossu
        if (mrt < 1.0) return null
        val vkmps = re * xke / 60.0
        return doubleArrayOf(mrt * ux * re, mrt * uy * re, mrt * uz * re, (mvt * ux + rvdot * vx) * vkmps, (mvt * uy + rvdot * vy) * vkmps, (mvt * uz + rvdot * vz) * vkmps)
    }
    fun at(utcMs: Long) = propagate((utcMs - tle.epochMs) / 60_000.0)

    // ---------- observer geometry ----------
    class Look(val ms: Long, val azDeg: Double, val altDeg: Double, val rangeKm: Double, val sunlit: Boolean, val latDeg: Double, val lonDeg: Double, val heightKm: Double)
    fun look(utcMs: Long, obs: Observer): Look? {
        val rv = at(utcMs) ?: return null
        val jd = AstroTime.jdFromMillis(utcMs); val g = Math.toRadians(EarthFrame.gmstDeg(jd))
        // TEME → pseudo Earth-fixed (polar motion ignored)
        val x = rv[0] * cos(g) + rv[1] * sin(g); val y = -rv[0] * sin(g) + rv[1] * cos(g); val z = rv[2]
        val a = 6378.137; val f = 1 / 298.257223563; val e2 = f * (2 - f)
        val lat = Math.toRadians(obs.latDeg); val lon = Math.toRadians(obs.lonDeg); val h = obs.elevationM / 1000
        val n = a / sqrt(1 - e2 * sin(lat).pow(2))
        val ox = (n + h) * cos(lat) * cos(lon); val oy = (n + h) * cos(lat) * sin(lon); val oz = (n * (1 - e2) + h) * sin(lat)
        val dx = x - ox; val dy = y - oy; val dz = z - oz
        val s = sin(lat) * cos(lon) * dx + sin(lat) * sin(lon) * dy - cos(lat) * dz
        val e = -sin(lon) * dx + cos(lon) * dy
        val zz = cos(lat) * cos(lon) * dx + cos(lat) * sin(lon) * dy + sin(lat) * dz
        val rng = sqrt(dx * dx + dy * dy + dz * dz)
        val alt = Math.toDegrees(asin(zz / rng)); val az = AMath.norm360(Math.toDegrees(atan2(e, -s)))
        // sub-satellite point (geodetic, iterative)
        val p = sqrt(x * x + y * y); var la = atan2(z, p); repeat(5) { val nn = a / sqrt(1 - e2 * sin(la).pow(2)); la = atan2(z + nn * e2 * sin(la), p) }
        val hh = p / cos(la) - a / sqrt(1 - e2 * sin(la).pow(2))
        // sunlit: cylindrical Earth shadow test using the Sun's geocentric direction (equatorial of date ≈ TEME)
        val sp = Ephemeris.position(Body.SUN, utcMs, false)
        val su = Vec3.fromSpherical(Math.toRadians(sp.raDeg), Math.toRadians(sp.decDeg))
        val r = Vec3(rv[0], rv[1], rv[2]); val proj = r.dot(su)
        val sunlit = proj > 0 || (r - su * proj).norm() > 6378.137
        return Look(utcMs, az, alt, rng, sunlit, Math.toDegrees(la), AMath.norm180(Math.toDegrees(atan2(y, x))), hh)
    }
    class Pass(val rise: Look, val max: Look, val set: Look, val visible: Boolean, val maxMagHint: String)
    /** Passes above [minAlt] in [fromMs, toMs); «visible» = satellite sunlit at maximum while the observer's Sun is below −6°. */
    fun passes(obs: Observer, fromMs: Long, toMs: Long, minAlt: Double = 10.0): List<Pass> {
        val out = ArrayList<Pass>(); var t = fromMs; var prev = look(t, obs) ?: return out
        var rise: Look? = null; var max: Look? = null
        while (t < toMs) {
            t += 20_000L; val l = look(t, obs) ?: break
            if (prev.altDeg < minAlt && l.altDeg >= minAlt) { rise = l; max = l }
            if (rise != null) { if (l.altDeg > max!!.altDeg) max = l
                if (l.altDeg < minAlt) { val sunAlt = RiseSet.horizontal(Body.SUN, max.ms.toDouble(), obs).altitudeDeg
                    out += Pass(rise, max, l, max.sunlit && sunAlt < -6, if (max.altDeg > 60) "بسیار درخشان" else if (max.altDeg > 30) "درخشان" else "کم‌ارتفاع"); rise = null; max = null } }
            prev = l
        }
        return out
    }
}
