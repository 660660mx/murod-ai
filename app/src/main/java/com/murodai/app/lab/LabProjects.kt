package com.murodai.app.lab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class LabProject(val name: String, val files: Map<String, String>) {
    val html: String get() = files["index.html"].orEmpty()
}

/** Laboratoriya loyihalari: har biri ilova ichki xotirasida alohida papka (index.html, style.css, script.js). */
class LabProjectStore(root: File) {
    private val dir = File(root, "lab").apply { mkdirs() }

    suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        dir.listFiles().orEmpty().filter { it.isDirectory }.sortedByDescending { it.lastModified() }.map { it.name }
    }

    suspend fun load(name: String): LabProject = withContext(Dispatchers.IO) {
        val d = File(dir, safe(name))
        val files = LabFiles.ALL.associateWith { f -> File(d, f).takeIf { it.exists() }?.readText().orEmpty() }
        LabProject(name, files)
    }

    suspend fun save(p: LabProject) {
        withContext(Dispatchers.IO) {
            val d = File(dir, safe(p.name)).apply { mkdirs() }
            p.files.forEach { (f, content) -> if (f in LabFiles.ALL) File(d, f).writeText(content) }
            d.setLastModified(System.currentTimeMillis())
        }
    }

    suspend fun delete(name: String) {
        withContext(Dispatchers.IO) { File(dir, safe(name)).deleteRecursively() }
    }

    suspend fun exportZip(p: LabProject, out: OutputStream) {
        withContext(Dispatchers.IO) {
            ZipOutputStream(out).use { zip ->
                p.files.forEach { (f, content) ->
                    zip.putNextEntry(ZipEntry("${safe(p.name)}/$f"))
                    zip.write(content.toByteArray())
                    zip.closeEntry()
                }
            }
        }
    }

    companion object {
        fun safe(name: String): String = name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "loyiha" }
    }
}

object LabFiles {
    const val HTML = "index.html"
    const val CSS = "style.css"
    const val JS = "script.js"
    val ALL = listOf(HTML, CSS, JS)

    /** index.html + style.css + script.js ni bitta sahifaga yig'adi (sandbox WebView uchun). */
    fun compose(files: Map<String, String>): String {
        var html = files[HTML].orEmpty().ifBlank { "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head><body></body></html>" }
        val css = files[CSS].orEmpty()
        val js = files[JS].orEmpty()
        val consoleBridge = "<script>window.onerror=function(m,s,l,c){console.error(m+' (qator '+l+')');};</script>"
        val head = consoleBridge + (if (css.isNotBlank()) "<style>\n$css\n</style>" else "")
        html = if (html.contains("<head>", ignoreCase = true)) html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>$head")
        else head + html
        if (js.isNotBlank()) {
            val tag = "<script>\n$js\n</script>"
            val idx = html.lastIndexOf("</body>", ignoreCase = true)
            html = if (idx >= 0) html.substring(0, idx) + tag + html.substring(idx) else html + tag
        }
        return html
    }
}

object LabTemplates {
    val names = listOf("Bo'sh veb-ilova", "Ilon o'yini (Canvas)", "Vazifalar ro'yxati", "Kalkulyator")

    fun get(index: Int): Map<String, String> = when (index) {
        1 -> snake
        2 -> todo
        3 -> calculator
        else -> blank
    }

    private val blank = mapOf(
        LabFiles.HTML to """<!DOCTYPE html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
<body>
  <h1>Salom, Murod AI Lab!</h1>
  <button id="btn">Bos</button>
  <p id="out"></p>
</body></html>""",
        LabFiles.CSS to """body { font-family: sans-serif; padding: 16px; background: #0f172a; color: #e2e8f0; }
button { padding: 10px 18px; border: 0; border-radius: 8px; background: #3b82f6; color: white; font-size: 16px; }""",
        LabFiles.JS to """let n = 0;
document.getElementById('btn').onclick = () => {
  n++;
  document.getElementById('out').textContent = 'Bosildi: ' + n;
  console.log('click', n);
};""",
    )

    private val snake = mapOf(
        LabFiles.HTML to """<!DOCTYPE html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no"></head>
<body>
  <div id="hud">Ochko: <span id="score">0</span> · Rekord: <span id="best">0</span></div>
  <canvas id="c" width="320" height="320"></canvas>
  <div id="pad">
    <button data-d="0,-1">▲</button>
    <div><button data-d="-1,0">◀</button><button id="pause">⏯</button><button data-d="1,0">▶</button></div>
    <button data-d="0,1">▼</button>
  </div>
</body></html>""",
        LabFiles.CSS to """body { margin:0; background:#111827; color:#f9fafb; font-family:sans-serif; display:flex; flex-direction:column; align-items:center; }
#hud { padding:10px; font-size:18px; }
canvas { background:#1f2937; border-radius:8px; touch-action:none; width:90vw; max-width:420px; height:auto; }
#pad { margin-top:12px; text-align:center; }
#pad button { width:64px; height:56px; margin:4px; font-size:22px; border:0; border-radius:10px; background:#374151; color:#fff; }""",
        LabFiles.JS to """const cv = document.getElementById('c'), ctx = cv.getContext('2d');
const N = 16, S = cv.width / N;
let snake, dir, nextDir, food, score, best = 0, paused = false, timer;
function reset() {
  snake = [{x:8,y:8},{x:7,y:8},{x:6,y:8}]; dir = {x:1,y:0}; nextDir = dir; score = 0; placeFood(); update();
}
function placeFood() {
  do { food = {x: Math.floor(Math.random()*N), y: Math.floor(Math.random()*N)}; }
  while (snake.some(p => p.x === food.x && p.y === food.y));
}
function update() { document.getElementById('score').textContent = score; document.getElementById('best').textContent = best; }
function step() {
  if (paused) return;
  dir = nextDir;
  const head = {x: (snake[0].x + dir.x + N) % N, y: (snake[0].y + dir.y + N) % N};
  if (snake.some(p => p.x === head.x && p.y === head.y)) { console.log("O'yin tugadi. Ochko: " + score); best = Math.max(best, score); reset(); return; }
  snake.unshift(head);
  if (head.x === food.x && head.y === food.y) { score++; placeFood(); update(); } else snake.pop();
  draw();
}
function draw() {
  ctx.fillStyle = '#1f2937'; ctx.fillRect(0, 0, cv.width, cv.height);
  ctx.fillStyle = '#ef4444'; ctx.fillRect(food.x*S+2, food.y*S+2, S-4, S-4);
  snake.forEach((p, i) => { ctx.fillStyle = i === 0 ? '#22c55e' : '#16a34a'; ctx.fillRect(p.x*S+1, p.y*S+1, S-2, S-2); });
}
function turn(dx, dy) { if (dx === -dir.x && dy === -dir.y) return; nextDir = {x:dx, y:dy}; }
document.querySelectorAll('#pad button[data-d]').forEach(b => b.onclick = () => { const [dx,dy] = b.dataset.d.split(',').map(Number); turn(dx,dy); });
document.getElementById('pause').onclick = () => paused = !paused;
const KEYS = {ArrowUp:[0,-1], ArrowDown:[0,1], ArrowLeft:[-1,0], ArrowRight:[1,0]};
document.addEventListener('keydown', e => { const k = KEYS[e.key]; if (k) turn(k[0], k[1]); });
let sx, sy;
cv.addEventListener('touchstart', e => { sx = e.touches[0].clientX; sy = e.touches[0].clientY; });
cv.addEventListener('touchend', e => { const dx = e.changedTouches[0].clientX - sx, dy = e.changedTouches[0].clientY - sy;
  if (Math.abs(dx) > Math.abs(dy)) turn(Math.sign(dx), 0); else turn(0, Math.sign(dy)); });
reset(); draw(); timer = setInterval(step, 140);""",
    )

    private val todo = mapOf(
        LabFiles.HTML to """<!DOCTYPE html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
<body>
  <h2>Vazifalar</h2>
  <form id="f"><input id="t" placeholder="Yangi vazifa..." autocomplete="off"><button>Qo'shish</button></form>
  <ul id="list"></ul>
</body></html>""",
        LabFiles.CSS to """body { font-family:sans-serif; padding:16px; max-width:520px; margin:auto; }
form { display:flex; gap:8px; } input { flex:1; padding:10px; font-size:16px; }
button { padding:10px 14px; } li { padding:8px 0; display:flex; gap:8px; align-items:center; }
li.done span { text-decoration: line-through; color:#888; } li span { flex:1; }""",
        LabFiles.JS to """let items = JSON.parse(localStorage.getItem('todos') || '[]');
const list = document.getElementById('list');
function save() { localStorage.setItem('todos', JSON.stringify(items)); render(); }
function render() {
  list.innerHTML = '';
  items.forEach((it, i) => {
    const li = document.createElement('li'); if (it.done) li.className = 'done';
    li.innerHTML = '<input type="checkbox"' + (it.done ? ' checked' : '') + '><span></span><button>✕</button>';
    li.querySelector('span').textContent = it.text;
    li.querySelector('input').onchange = () => { it.done = !it.done; save(); };
    li.querySelector('button').onclick = () => { items.splice(i, 1); save(); };
    list.appendChild(li);
  });
}
document.getElementById('f').onsubmit = e => { e.preventDefault(); const t = document.getElementById('t');
  if (t.value.trim()) { items.push({text: t.value.trim(), done: false}); t.value = ''; save(); } };
render();""",
    )

    private val calculator = mapOf(
        LabFiles.HTML to """<!DOCTYPE html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
<body><div id="calc"><input id="d" readonly value="0"><div id="keys"></div></div></body></html>""",
        LabFiles.CSS to """body { background:#0b1020; display:flex; justify-content:center; padding-top:24px; font-family:sans-serif; }
#calc { width: 300px; } #d { width:100%; box-sizing:border-box; font-size:32px; text-align:right; padding:12px; border-radius:10px; border:0; margin-bottom:10px; }
#keys { display:grid; grid-template-columns: repeat(4, 1fr); gap:8px; }
#keys button { height:60px; font-size:22px; border:0; border-radius:10px; background:#1e293b; color:#fff; }
#keys button.op { background:#f59e0b; }""",
        LabFiles.JS to """const d = document.getElementById('d'), keys = document.getElementById('keys');
const layout = ['C','(',')','/','7','8','9','*','4','5','6','-','1','2','3','+','0','.','⌫','='];
let expr = '';
layout.forEach(k => { const b = document.createElement('button'); b.textContent = k; if ('/*-+='.includes(k)) b.className = 'op';
  b.onclick = () => press(k); keys.appendChild(b); });
function press(k) {
  if (k === 'C') expr = ''; else if (k === '⌫') expr = expr.slice(0, -1);
  else if (k === '=') { try { if (!/^[0-9+\-*/().\s]*$/.test(expr)) throw 0; expr = String(Function('return (' + expr + ')')()); } catch (e) { console.error('Xato ifoda'); expr = ''; } }
  else expr += k;
  d.value = expr || '0';
}""",
    )
}
