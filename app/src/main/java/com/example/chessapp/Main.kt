package com.example.chessapp

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.display.*
import android.media.*
import android.media.projection.*
import android.os.*
import android.provider.Settings
import android.util.AttributeSet
import android.view.*
import android.widget.*
import java.io.*
import java.util.concurrent.Executors
import kotlin.math.*

class ChessGame {
    private val b = CharArray(64)
    var white = true; private set
    private val hist = ArrayList<String>()
    var sel = -1; var hf = -1; var ht = -1
    init { reset() }
    fun reset() {
        val s = "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR"
        for (i in 0..63) b[i] = s[i]
        white = true; hist.clear(); sel = -1; hf = -1; ht = -1
    }
    fun pieceAt(s: Int) = b[s]
    fun isW(c: Char) = c in 'A'..'Z'
    fun isB(c: Char) = c in 'a'..'z'
    private fun inB(r: Int, c: Int) = r in 0..7 && c in 0..7
    private fun enemy(t: Char, p: Char) = if (isW(p)) isB(t) else isW(t)
    private fun ser(): String { val sb = StringBuilder(65); for (c in b) sb.append(c); sb.append(if (white) 'w' else 'b'); return sb.toString() }
    private fun deser(s: String) { for (i in 0..63) b[i] = s[i]; white = s[64] == 'w'; sel = -1; hf = -1; ht = -1 }
    fun pushH() { hist.add(ser()) }
    fun undo(): Boolean { if (hist.isEmpty()) return false; deser(hist.removeAt(hist.size - 1)); return true }
    fun setFen(fen: String) {
        val p = fen.trim().split(" ")
        val rows = p[0].split("/")
        var idx = 0
        for (r in 0..7) {
            var c = 0
            for (ch in rows[r]) {
                if (ch.isDigit()) {
                    val n = ch - '0'
                    for (i in 0 until n) if (idx < 64) b[idx++] = '.'
                    c += n
                } else {
                    if (idx < 64) b[idx++] = ch
                    c++
                }
            }
            while (c < 8 && idx < 64) { b[idx++] = '.'; c++ }
        }
        white = p.getOrNull(1) == "w"; sel = -1; hf = -1; ht = -1
    }
    fun moves(sq: Int): List<Int> {
        val p = b[sq]
        if (p == '.') return emptyList()
        if (white && !isW(p)) return emptyList()
        if (!white && !isB(p)) return emptyList()
        val m = ArrayList<Int>(); val r = sq / 8; val c = sq % 8
        when (p.uppercaseChar()) {
            'P' -> {
                val d = if (white) -1 else 1; val sr = if (white) 6 else 1
                if (inB(r + d, c) && b[(r + d) * 8 + c] == '.') {
                    m.add((r + d) * 8 + c)
                    if (r == sr && inB(r + 2 * d, c) && b[(r + 2 * d) * 8 + c] == '.') m.add((r + 2 * d) * 8 + c)
                }
                for (dc in intArrayOf(-1, 1)) {
                    val nr = r + d; val nc = c + dc
                    if (inB(nr, nc)) { val t = b[nr * 8 + nc]; if (t != '.' && enemy(t, p)) m.add(nr * 8 + nc) }
                }
            }
            'N' -> {
                val js = arrayOf(intArrayOf(-2,-1),intArrayOf(-2,1),intArrayOf(-1,-2),intArrayOf(-1,2),intArrayOf(1,-2),intArrayOf(1,2),intArrayOf(2,-1),intArrayOf(2,1))
                for (j in js) { val nr = r + j[0]; val nc = c + j[1]; if (inB(nr, nc)) { val t = b[nr * 8 + nc]; if (t == '.' || enemy(t, p)) m.add(nr * 8 + nc) } }
            }
            'B' -> slide(r, c, p, m, intArrayOf(-1,-1,-1,1,1,-1,1,1))
            'R' -> slide(r, c, p, m, intArrayOf(-1,0,1,0,0,-1,0,1))
            'Q' -> slide(r, c, p, m, intArrayOf(-1,-1,-1,1,1,-1,1,1,-1,0,1,0,0,-1,0,1))
            'K' -> for (dr in -1..1) for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr; val nc = c + dc
                if (inB(nr, nc)) { val t = b[nr * 8 + nc]; if (t == '.' || enemy(t, p)) m.add(nr * 8 + nc) }
            }
        }
        return m
    }
    private fun slide(r: Int, c: Int, p: Char, m: MutableList<Int>, d: IntArray) {
        var i = 0
        while (i < d.size) {
            val dr = d[i]; val dc = d[i + 1]; var nr = r + dr; var nc = c + dc
            while (inB(nr, nc)) {
                val idx = nr * 8 + nc; val t = b[idx]
                if (t == '.') m.add(idx) else { if (enemy(t, p)) m.add(idx); break }
                nr += dr; nc += dc
            }
            i += 2
        }
    }
    fun move(f: Int, t: Int): Boolean {
        if (t !in moves(f)) return false
        pushH(); val p = b[f]; b[t] = p; b[f] = '.'
        if (p == 'P' && t / 8 == 0) b[t] = 'Q'
        if (p == 'p' && t / 8 == 7) b[t] = 'q'
        white = !white; sel = -1; hf = -1; ht = -1; return true
    }
    fun fen(): String {
        val sb = StringBuilder()
        for (r in 0..7) {
            var e = 0
            for (c in 0..7) { val p = b[r * 8 + c]; if (p == '.') e++ else { if (e > 0) { sb.append(e); e = 0 }; sb.append(p) } }
            if (e > 0) sb.append(e); if (r < 7) sb.append('/')
        }
        sb.append(' ').append(if (white) 'w' else 'b').append(" - - 0 1"); return sb.toString()
    }
    fun uci(u: String): Pair<Int, Int>? {
        if (u.length < 4) return null
        val fc = u[0] - 'a'; val fr = 8 - (u[1] - '0'); val tc = u[2] - 'a'; val tr = 8 - (u[3] - '0')
        if (!inB(fr, fc) || !inB(tr, tc)) return null
        return Pair(fr * 8 + fc, tr * 8 + tc)
    }
    fun best(): Pair<Int, Int>? {
        val all = ArrayList<Pair<Int, Int>>()
        for (sq in 0..63) {
            val p = b[sq]; if (p == '.') continue
            if (white && !isW(p)) continue; if (!white && !isB(p)) continue
            for (t in moves(sq)) all.add(Pair(sq, t))
        }
        if (all.isEmpty()) return null
        all.sortByDescending { score(it.first, it.second) }; return all[0]
    }
    fun setHint(f: Int, t: Int) { hf = f; ht = t }
    private fun score(f: Int, t: Int): Int {
        val tg = b[t].uppercaseChar(); val pc = b[f].uppercaseChar()
        val cap = when (tg) { 'Q' -> 90; 'R' -> 50; 'B', 'N' -> 30; 'P' -> 10; else -> 0 }
        val cen = (3 - abs(t / 8 - 3.5).toInt()) + (3 - abs(t % 8 - 3.5).toInt())
        val pb = when (pc) { 'P' -> 1; 'N', 'B' -> 2; 'R' -> 1; 'Q' -> 3; else -> 0 }
        return cap + cen + pb
    }
}
class CheckersGame {
    val b = CharArray(64); var red = true; var sel = -1; var must = -1; var hf = -1; var ht = -1
    init { reset() }
    fun reset() {
        for (i in 0..63) b[i] = '.'
        for (r in 0..2) for (c in 0..7) if ((r + c) % 2 == 1) b[r * 8 + c] = 'r'
        for (r in 5..7) for (c in 0..7) if ((r + c) % 2 == 1) b[r * 8 + c] = 'b'
        red = true; sel = -1; must = -1; hf = -1; ht = -1; computeMust()
    }
    fun pieceAt(s: Int) = b[s]
    fun isRed(p: Char) = p == 'r' || p == 'R'
    fun isBlack(p: Char) = p == 'b' || p == 'B'
    fun isKing(p: Char) = p == 'R' || p == 'B'
    private fun inB(r: Int, c: Int) = r in 0..7 && c in 0..7
    private fun enemy(p: Char, q: Char) = if (isRed(p)) isBlack(q) else isRed(q)
    private fun dirs(p: Char): List<Pair<Int, Int>> {
        val res = ArrayList<Pair<Int, Int>>()
        if (isRed(p)) { res.add(Pair(-1,-1)); res.add(Pair(-1,1)); if (isKing(p)) { res.add(Pair(1,-1)); res.add(Pair(1,1)) } }
        else { res.add(Pair(1,-1)); res.add(Pair(1,1)); if (isKing(p)) { res.add(Pair(-1,-1)); res.add(Pair(-1,1)) } }
        return res
    }
    fun moves(sq: Int): List<Int> {
        val p = b[sq]; if (p == '.') return emptyList()
        if (red && !isRed(p)) return emptyList(); if (!red && !isBlack(p)) return emptyList()
        if (must != -1 && must != sq) return emptyList()
        val m = ArrayList<Int>(); val r = sq / 8; val c = sq % 8; var jump = false
        for ((dr, dc) in dirs(p)) {
            val nr = r + dr; val nc = c + dc; if (!inB(nr, nc)) continue
            val mid = nr * 8 + nc; val mr = r + 2 * dr; val mc = c + 2 * dc
            if (inB(mr, mc)) { val d = mr * 8 + mc; if (b[mid] != '.' && enemy(p, b[mid]) && b[d] == '.') { m.add(d); jump = true } }
        }
        if (!jump) for ((dr, dc) in dirs(p)) { val nr = r + dr; val nc = c + dc; if (inB(nr, nc) && b[nr * 8 + nc] == '.') m.add(nr * 8 + nc) }
        return m
    }
    fun allMoves(): List<Pair<Int, Int>> {
        val res = ArrayList<Pair<Int, Int>>()
        for (sq in 0..63) { val p = b[sq]; if (p == '.') continue; if (red && !isRed(p)) continue; if (!red && !isBlack(p)) continue; for (t in moves(sq)) res.add(Pair(sq, t)) }
        return res
    }
    fun computeMust() {
        must = -1
        for (sq in 0..63) {
            val p = b[sq]; if (p == '.') continue
            if (red && !isRed(p)) continue; if (!red && !isBlack(p)) continue
            val r = sq / 8; val c = sq % 8
            for ((dr, dc) in dirs(p)) {
                val nr = r + dr; val nc = c + dc; if (!inB(nr, nc)) continue
                val mid = nr * 8 + nc; val mr = r + 2 * dr; val mc = c + 2 * dc
                if (inB(mr, mc) && b[mid] != '.' && enemy(p, b[mid]) && b[mr * 8 + mc] == '.') { must = sq; return }
            }
        }
    }
    fun apply(f: Int, t: Int): Boolean {
        if (t !in moves(f)) return false
        val p = b[f]; val fr = f / 8; val fc = f % 8; val tr = t / 8; val tc = t % 8
        val jump = abs(tr - fr) == 2 && abs(tc - fc) == 2
        if (jump) b[(fr + (tr - fr) / 2) * 8 + (fc + (tc - fc) / 2)] = '.'
        b[t] = p; b[f] = '.'
        if (p == 'r' && tr == 7) b[t] = 'R'; if (p == 'b' && tr == 0) b[t] = 'B'
        var further = false
        if (jump) {
            val r = t / 8; val c = t % 8
            for ((dr, dc) in dirs(b[t])) {
                val nr = r + dr; val nc = c + dc; if (!inB(nr, nc)) continue
                val mid = nr * 8 + nc; val mr = r + 2 * dr; val mc = c + 2 * dc
                if (inB(mr, mc) && b[mid] != '.' && enemy(b[t], b[mid]) && b[mr * 8 + mc] == '.') { further = true; break }
            }
        }
        if (further) { sel = t; must = t } else { red = !red; sel = -1; hf = -1; ht = -1; computeMust() }
        return true
    }
    fun bestMove(): Pair<Int, Int>? = allMoves().maxByOrNull { val (f, t) = it; if (abs(t / 8 - f / 8) == 2) 10 else 0 }
    fun setHint(f: Int, t: Int) { hf = f; ht = t }
}
class ChessBoardView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    var game: ChessGame? = null; var onMove: (() -> Unit)? = null
    private val lp = Paint().apply { color = Color.rgb(235,210,185) }
    private val dp = Paint().apply { color = Color.rgb(115,75,140) }
    private val hp = Paint().apply { color = Color.argb(140,255,230,80); style = Paint.Style.FILL }
    private val sp = Paint().apply { color = Color.argb(160,80,255,140); style = Paint.Style.FILL }
    private val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210,40,255,120); style = Paint.Style.STROKE; strokeWidth = 12f; strokeCap = Paint.Cap.ROUND }
    private val ph = Path()
    private val pw = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; setShadowLayer(4f,2f,2f,Color.BLACK) }
    private val pb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(25,25,30); textAlign = Paint.Align.CENTER; setShadowLayer(4f,2f,2f,Color.LTGRAY) }
    private var sq = 0f; private var bl = 0f; private var bt = 0f; private var leg = emptyList<Int>()
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w,h,ow,oh); val s = min(w,h); sq = s/8f; bl = (w-s)/2f; bt = (h-s)/2f
        pw.textSize = sq*0.72f; pb.textSize = sq*0.72f; ap.strokeWidth = sq*0.09f
    }
    override fun onDraw(cv: Canvas) {
        val g = game ?: return
        for (r in 0..7) for (c in 0..7) {
            val l = bl+c*sq; val t = bt+r*sq; val i = r*8+c
            cv.drawRect(l,t,l+sq,t+sq, if ((r+c)%2==0) lp else dp)
            if (i==g.sel) cv.drawRect(l,t,l+sq,t+sq,sp) else if (i in leg) cv.drawCircle(l+sq/2f,t+sq/2f,sq*0.15f,hp)
            val p = g.pieceAt(i)
            if (p != '.') {
                val gl = when(p.uppercaseChar()){ 'K'->"♚";'Q'->"♛";'R'->"♜";'B'->"♝";'N'->"♞";'P'->"♟";else->"" }
                val pt = if(g.isW(p)) pw else pb
                cv.drawText(gl, l+sq/2f, t+sq/2f-(pt.descent()+pt.ascent())/2f, pt)
            }
        }
        if (g.hf>=0 && g.ht>=0) arrow(cv,g.hf,g.ht)
    }
    private fun arrow(cv: Canvas, f: Int, t: Int) {
        val fx = bl+(f%8)*sq+sq/2f; val fy = bt+(f/8)*sq+sq/2f; val tx = bl+(t%8)*sq+sq/2f; val ty = bt+(t/8)*sq+sq/2f
        val dx = tx-fx; val dy = ty-fy; val len = hypot(dx.toDouble(),dy.toDouble()).toFloat().coerceAtLeast(1f)
        val ux = dx/len; val uy = dy/len; val hh = sq*0.32f; val px = tx-ux*hh*0.4f; val py = ty-uy*hh*0.4f
        cv.drawLine(fx,fy,px,py,ap); val nx = -uy; val ny = ux; ph.reset(); ph.moveTo(tx,ty)
        ph.lineTo(px+nx*hh*0.5f,py+ny*hh*0.5f); ph.lineTo(px-nx*hh*0.5f,py-ny*hh*0.5f); ph.close()
        cv.drawPath(ph, Paint(ap).apply{style=Paint.Style.FILL})
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action!=MotionEvent.ACTION_DOWN) return true
        val g = game ?: return true; val c = ((e.x-bl)/sq).toInt(); val r = ((e.y-bt)/sq).toInt()
        if (r !in 0..7 || c !in 0..7) return true
        val i = r*8+c
        if (g.sel==-1) { if (g.moves(i).isNotEmpty()){ g.sel=i; leg=g.moves(i); invalidate() } }
        else if (i==g.sel){ g.sel=-1; leg=emptyList(); invalidate() }
        else if (g.move(g.sel,i)){ leg=emptyList(); invalidate(); onMove?.invoke() }
        else if (g.moves(i).isNotEmpty()){ g.sel=i; leg=g.moves(i); invalidate() }
        return true
    }
    fun refresh(){ val g=game; leg=if(g!=null&&g.sel!=-1) g.moves(g.sel) else emptyList(); invalidate() }
}
class CheckersBoardView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    var game: CheckersGame? = null; var onMove: (() -> Unit)? = null
    private val lp = Paint().apply { color = Color.rgb(240,220,190) }
    private val dp = Paint().apply { color = Color.rgb(120,80,60) }
    private val hp = Paint().apply { color = Color.argb(140,255,230,80); style = Paint.Style.FILL }
    private val sp = Paint().apply { color = Color.argb(160,80,255,140); style = Paint.Style.FILL }
    private val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(200,30,30); style = Paint.Style.FILL }
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30,30,30); style = Paint.Style.FILL }
    private val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.YELLOW; textAlign = Paint.Align.CENTER }
    private val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210,40,255,120); style = Paint.Style.STROKE; strokeWidth = 12f; strokeCap = Paint.Cap.ROUND }
    private val ph = Path(); private var sq = 0f; private var bl = 0f; private var bt = 0f; private var leg = emptyList<Int>()
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w,h,ow,oh); val s = min(w,h); sq=s/8f; bl=(w-s)/2f; bt=(h-s)/2f; cp.textSize=sq*0.4f; ap.strokeWidth=sq*0.09f
    }
    override fun onDraw(cv: Canvas) {
        val g = game ?: return
        for (r in 0..7) for (c in 0..7) {
            val l = bl+c*sq; val t = bt+r*sq; val i = r*8+c
            cv.drawRect(l,t,l+sq,t+sq, if ((r+c)%2==1) dp else lp)
            if (i==g.sel) cv.drawRect(l,t,l+sq,t+sq,sp) else if (i in leg) cv.drawCircle(l+sq/2f,t+sq/2f,sq*0.15f,hp)
            val p = g.pieceAt(i)
            if (p!='.') { cv.drawCircle(l+sq/2f,t+sq/2f,sq*0.36f, if(g.isRed(p)) rp else bp); if(g.isKing(p)) cv.drawText("K",l+sq/2f,t+sq/2f-(cp.descent()+cp.ascent())/2f,cp) }
        }
        if (g.hf>=0 && g.ht>=0) arrow(cv,g.hf,g.ht)
    }
    private fun arrow(cv: Canvas, f: Int, t: Int) {
        val fx=bl+(f%8)*sq+sq/2f; val fy=bt+(f/8)*sq+sq/2f; val tx=bl+(t%8)*sq+sq/2f; val ty=bt+(t/8)*sq+sq/2f
        val dx=tx-fx; val dy=ty-fy; val len=hypot(dx.toDouble(),dy.toDouble()).toFloat().coerceAtLeast(1f); val ux=dx/len; val uy=dy/len
        val hh=sq*0.32f; val px=tx-ux*hh*0.4f; val py=ty-uy*hh*0.4f; cv.drawLine(fx,fy,px,py,ap); val nx=-uy; val ny=ux
        ph.reset(); ph.moveTo(tx,ty); ph.lineTo(px+nx*hh*0.5f,py+ny*hh*0.5f); ph.lineTo(px-nx*hh*0.5f,py-ny*hh*0.5f); ph.close()
        cv.drawPath(ph, Paint(ap).apply{style=Paint.Style.FILL})
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action!=MotionEvent.ACTION_DOWN) return true
        val g=game?:return true; val c=((e.x-bl)/sq).toInt(); val r=((e.y-bt)/sq).toInt()
        if (r !in 0..7 || c !in 0..7) return true; val i=r*8+c
        if (g.sel==-1){ if(g.moves(i).isNotEmpty()){ g.sel=i; leg=g.moves(i); invalidate() } }
        else if(i==g.sel){ g.sel=-1; leg=emptyList(); invalidate() }
        else if(g.apply(g.sel,i)){ leg=emptyList(); invalidate(); onMove?.invoke() }
        else if(g.moves(i).isNotEmpty()){ g.sel=i; leg=g.moves(i); invalidate() }
        return true
    }
    fun refresh(){ val g=game; leg=if(g!=null&&g.sel!=-1) g.moves(g.sel) else emptyList(); invalidate() }
}
class OverlayArrowView(c: Context) : FrameLayout(c) {
    private var fx=-1f; private var fy=-1f; private var tx=-1f; private var ty=-1f
    private val ap=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(220,40,255,120);style=Paint.Style.STROKE;strokeWidth=12f;strokeCap=Paint.Cap.ROUND}
    private val hp=Path()
    fun setArrow(a:Float,b:Float,c:Float,d:Float){fx=a;fy=b;tx=c;ty=d;invalidate()}
    override fun dispatchDraw(cv: Canvas) {
        super.dispatchDraw(cv); if(fx<0||fy<0) return
        val dx=tx-fx; val dy=ty-fy; val len=hypot(dx.toDouble(),dy.toDouble()).toFloat().coerceAtLeast(1f); val ux=dx/len; val uy=dy/len
        val hl=36f; val px=tx-ux*hl*0.4f; val py=ty-uy*hl*0.4f; cv.drawLine(fx,fy,px,py,ap); val nx=-uy; val ny=ux
        hp.reset(); hp.moveTo(tx,ty); hp.lineTo(px+nx*hl*0.5f,py+ny*hl*0.5f); hp.lineTo(px-nx*hl*0.5f,py-ny*hl*0.5f); hp.close()
        cv.drawPath(hp,Paint(ap).apply{style=Paint.Style.FILL})
    }
}
class StockfishBridge(private val c: Context) {
    private var pr: java.lang.Process? = null
    private var out: OutputStreamWriter? = null
    private var inp: BufferedReader? = null
    @Volatile private var ok = false
    fun start(): Boolean {
        val b = ensureBinary() ?: return false
        return try {
            val p = ProcessBuilder(b.absolutePath).redirectErrorStream(true).start()
            pr = p; out = OutputStreamWriter(p.outputStream); inp = BufferedReader(InputStreamReader(p.inputStream))
            send("uci"); wait("uciok", 5000)
            val nn = File(c.filesDir, "nn.nnue")
            if (nn.exists()) send("setoption name EvalFile value " + nn.absolutePath)
            send("setoption name UCI_LimitStrength value true")
            send("setoption name UCI_Elo value 2500")
            send("setoption name Skill Level value 20")
            send("setoption name Threads value 2")
            send("setoption name Hash value 64")
            send("isready"); wait("readyok", 5000)
            ok = true; true
        } catch (e: Exception) { stop(); false }
    }
    private fun ensureBinary(): File? {
        val dst = File(c.filesDir, "stockfish")
        if (dst.exists() && dst.canExecute()) return dst
        try {
            c.assets.open("stockfish").use { i -> dst.outputStream().use { i.copyTo(it) } }
            dst.setExecutable(true, false)
            return dst
        } catch (_: Exception) {}
        val nd = File(c.applicationInfo.nativeLibraryDir, "libstockfish.so")
        return if (nd.exists() && nd.canExecute()) nd else null
    }
    private fun send(s: String) { val w = out ?: return; w.write(s); w.write("\n"); w.flush() }
    private fun wait(t: String, ms: Long): Boolean {
        val r = inp ?: return false; val d = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < d) {
            if (r.ready()) { if (r.readLine()?.trim() == t) return true } else Thread.sleep(20)
        }
        return false
    }
    fun best(fen: String, depth: Int = 15): String? {
        if (!ok) return null
        send("position fen $fen"); send("go depth $depth")
        val r = inp ?: return null; val d = System.currentTimeMillis() + 20000
        while (System.currentTimeMillis() < d) {
            if (r.ready()) {
                val l = r.readLine() ?: return null
                if (l.startsWith("bestmove")) { val p = l.split(" "); return if (p.size >= 2 && p[1] != "(none)") p[1] else null }
            } else Thread.sleep(20)
        }
        send("stop"); return null
    }
    fun stop() {
        ok = false
        try { out?.close() } catch (_: Exception) {}
        try { inp?.close() } catch (_: Exception) {}
        try { pr?.destroy() } catch (_: Exception) {}
        out = null; inp = null; pr = null
    }
}
class ScreenBotService : Service() {
    private var proj: MediaProjection?=null; private var vd: VirtualDisplay?=null; private var ir: ImageReader?=null
    private var ov: OverlayArrowView?=null; private var wm: WindowManager?=null
    private val h = Handler(Looper.getMainLooper()); private val ex = Executors.newSingleThreadExecutor()
    private val game = ChessGame(); private val sf = StockfishBridge(this)
    private var sw=0; private var sh=0; private var dn=1f
    private val loop = object : Runnable { override fun run() { grab(); h.postDelayed(this,1500) } }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate(); wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics; sw=dm.widthPixels; sh=dm.heightPixels; dn=dm.density
        ex.execute { sf.start() }; overlay()
    }
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        fg(); val rc = i?.getIntExtra("rc",0)?:0; val d = i?.getParcelableExtra<Intent>("d")
        if (d!=null && proj==null) { proj=(getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).getMediaProjection(rc,d); capture() }
        return START_STICKY
    }
    private fun fg() {
        val id="sbc"
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel(id,"Bot",NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this,id).setContentTitle("Screen Bot").setContentText("Elo 2500 | Depth 15").setSmallIcon(android.R.drawable.ic_menu_compass).build()
        startForeground(77,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }
    private fun capture() {
        val p=proj?:return; ir=ImageReader.newInstance(sw,sh,PixelFormat.RGBA_8888,2)
        vd=p.createVirtualDisplay("SBC",sw,sh,dn.toInt(),DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,ir?.surface,null,h); h.post(loop)
    }
    private fun overlay() {
        val w=wm?:return; val v=OverlayArrowView(this)
        val p=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT)
        p.gravity=Gravity.TOP or Gravity.START; w.addView(v,p); ov=v
    }
    private fun grab() {
        val r=ir?:return; val img=r.acquireLatestImage()?:return
        try {
            val pl=img.planes[0]; val ps=pl.pixelStride; val rs=pl.rowStride; val pad=rs-ps*sw
            val bm=Bitmap.createBitmap(sw+pad/ps,sh,Bitmap.Config.ARGB_8888); bm.copyPixelsFromBuffer(pl.buffer)
            val cr=Bitmap.createBitmap(bm,0,0,sw,sh); scan(cr); cr.recycle(); bm.recycle()
        } catch(_:Exception){} finally { img.close() }
    }
    private fun scan(b: Bitmap) {
        val bs=min(sw,sh)*0.9f; val l=(sw-bs)/2f; val t=(sh-bs)/2f; val s=bs/8f; val ch=CharArray(64)
        for (r in 0..7) for (c in 0..7) {
            val x=(l+c*s+s/2f).toInt().coerceIn(0,sw-1); val y=(t+r*s+s/2f).toInt().coerceIn(0,sh-1)
            val px=b.getPixel(x,y); val lum=(Color.red(px)+Color.green(px)+Color.blue(px))/3
            val base=if((r+c)%2==0) 205 else 105; val df=abs(lum-base)
            ch[r*8+c]=when{ df<28->'.'; lum>base+25->'P'; else->'p' }
        }
        val fb=StringBuilder()
        for (r in 0..7) { var e=0; for (c in 0..7) { val v=ch[r*8+c]; if(v=='.') e++ else { if(e>0){fb.append(e);e=0}; fb.append(v) } }; if(e>0) fb.append(e); if(r<7) fb.append('/') }
        val fen="$fb w - - 0 1"
        ex.execute {
            var mv=sf.best(fen,15)?.let{game.uci(it)}
            if (mv==null){ game.setFen(fen); mv=game.best() }
            val m=mv; h.post { if(m!=null) ov?.setArrow(l+(m.first%8+0.5f)*s,t+(m.first/8+0.5f)*s,l+(m.second%8+0.5f)*s,t+(m.second/8+0.5f)*s) }
        }
    }
    override fun onDestroy() {
        super.onDestroy(); h.removeCallbacksAndMessages(null)
        try{vd?.release()}catch(_:Exception){}; try{ir?.close()}catch(_:Exception){}; try{proj?.stop()}catch(_:Exception){}
        ov?.let{try{wm?.removeView(it)}catch(_:Exception){}}; ex.execute{sf.stop()}; ex.shutdown()
    }
    companion object { fun start(c: Context, rc: Int, d: Intent) { val i=Intent(c,ScreenBotService::class.java).putExtra("rc",rc).putExtra("d",d); c.startForegroundService(i) } }
}
class MainActivity : Activity() {
    private lateinit var cont: FrameLayout
    private lateinit var cv: ChessBoardView
    private lateinit var kv: CheckersBoardView
    private lateinit var sv: TextView
    private lateinit var chess: ChessGame
    private lateinit var checkers: CheckersGame
    private lateinit var sf: StockfishBridge
    private val ex = Executors.newSingleThreadExecutor()
    private val mh = Handler(Looper.getMainLooper())
    private val RQ = 1001
    private var chessMode = true
    private var aiBusy = false
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF1B1028.toInt()) }
        sv = TextView(this).apply { setTextColor(Color.WHITE); textSize = 15f; gravity = Gravity.CENTER; setPadding(16,16,16,16) }
        root.addView(sv, LinearLayout.LayoutParams(-1,-2))
        cont = FrameLayout(this); root.addView(cont, LinearLayout.LayoutParams(-1,0,1f))
        cv = ChessBoardView(this); kv = CheckersBoardView(this)
        chess = ChessGame(); checkers = CheckersGame(); cv.game = chess; kv.game = checkers
        cont.addView(cv, FrameLayout.LayoutParams(-1,-1))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
        row.addView(btn("Mode") { chessMode = !chessMode; cont.removeAllViews(); cont.addView(if(chessMode) cv else kv, FrameLayout.LayoutParams(-1,-1)); upd() }, LinearLayout.LayoutParams(0,-2,1f))
        row.addView(btn("New") { if(chessMode){chess.reset();cv.refresh()}else{checkers.reset();kv.refresh()}; aiBusy=false; upd() }, LinearLayout.LayoutParams(0,-2,1f))
        row.addView(btn("Undo") { if(chessMode){if(chess.undo()){chess.undo();cv.refresh()}}else{checkers.reset();kv.refresh()}; upd() }, LinearLayout.LayoutParams(0,-2,1f))
        row.addView(btn("Hint") { hint() }, LinearLayout.LayoutParams(0,-2,1f))
        root.addView(row)
        root.addView(btn("Start Screen Reader Bot") { bot() }, LinearLayout.LayoutParams(-1,-2))
        setContentView(root)
        try { assets.open("nn.nnue").use { i -> File(filesDir,"nn.nnue").outputStream().use { i.copyTo(it) } } } catch(_:Exception){}
        sf = StockfishBridge(this); ex.execute { sf.start() }
        cv.onMove = { upd(); hint(); ai() }
        kv.onMove = { upd(); hint(); ai() }
        upd()
    }
    private fun upd() { sv.text = if(chessMode) (if(chess.white)"White" else "Black")+" | Chess | Elo 2500 | Depth 15" else (if(checkers.red)"Red" else "Black")+" | Checkers" }
    private fun hint() {
        if (chessMode) { val fen=chess.fen(); ex.execute { val mv=sf.best(fen,15)?.let{chess.uci(it)}?:chess.best(); mh.post { if(mv!=null){chess.setHint(mv.first,mv.second);cv.refresh()} } } }
        else { val mv=checkers.bestMove(); if(mv!=null){checkers.setHint(mv.first,mv.second);kv.refresh()} }
    }
    private fun ai() {
        if (aiBusy) return
        if (chessMode && !chess.white) {
            aiBusy=true; val fen=chess.fen(); ex.execute {
                val mv=sf.best(fen,15)?.let{chess.uci(it)}?:chess.best()
                mh.post { if(mv!=null){ chess.setHint(mv.first,mv.second); cv.refresh(); mh.postDelayed({ chess.move(mv.first,mv.second); cv.refresh(); aiBusy=false; upd() },300) } else aiBusy=false }
            }
        } else if (!chessMode && !checkers.red) {
            aiBusy=true; val mv=checkers.bestMove()
            if(mv!=null){ checkers.setHint(mv.first,mv.second); kv.refresh(); mh.postDelayed({ checkers.apply(mv.first,mv.second); kv.refresh(); aiBusy=false; upd() },300) } else aiBusy=false
        }
    }
    private fun bot() {
        if (!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); return }
        val m=getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(m.createScreenCaptureIntent(),RQ)
    }
    override fun onActivityResult(rq: Int, rc: Int, d: Intent?) { super.onActivityResult(rq,rc,d); if(rq==RQ&&rc==RESULT_OK&&d!=null) ScreenBotService.start(this,rc,d) }
    override fun onDestroy() { super.onDestroy(); ex.execute{sf.stop()}; ex.shutdown() }
}
