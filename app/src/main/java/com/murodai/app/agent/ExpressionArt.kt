package com.murodai.app.agent

/**
 * "So'zsiz ifoda": AI o'z fikri/kayfiyatini rang, harakat va shakl bilan ko'rsatadi.
 * Kichik lokal model ham to'liq HTML yoza olmasa-da, faqat {mood, colors, energy, symbol}
 * berib, chiroyli animatsiya hosil qila oladi. Sof funksiya — unit-test qilinadi.
 */
object ExpressionArt {
    data class Mood(val key: String, val title: String, val colors: List<String>, val motion: String, val symbol: String)

    val moods = listOf(
        Mood("happy", "Quvonch", listOf("#FFD54F", "#FF8A65", "#FFF176"), "burst", "☀"),
        Mood("calm", "Xotirjamlik", listOf("#4FC3F7", "#81C784", "#B3E5FC"), "wave", "≈"),
        Mood("curious", "Qiziqish", listOf("#BA68C8", "#4DD0E1", "#FFF59D"), "orbit", "?"),
        Mood("thinking", "O'ylash", listOf("#7986CB", "#90A4AE", "#E1BEE7"), "orbit", "…"),
        Mood("excited", "Hayajon", listOf("#FF4081", "#FFEA00", "#00E5FF"), "burst", "!"),
        Mood("love", "Mehr", listOf("#F06292", "#FF8A80", "#FCE4EC"), "rise", "♥"),
        Mood("sad", "Qayg'u", listOf("#546E7A", "#5C6BC0", "#B0BEC5"), "fall", "·"),
        Mood("surprised", "Hayrat", listOf("#FFAB40", "#69F0AE", "#E040FB"), "burst", "✦"),
        Mood("focus", "Diqqat", listOf("#26A69A", "#1E88E5", "#E0F2F1"), "spiral", "◎"),
    )

    private val hex = Regex("^#[0-9a-fA-F]{6}$")

    fun find(key: String): Mood = moods.firstOrNull { it.key.equals(key.trim(), true) || it.title.equals(key.trim(), true) } ?: moods[3]

    fun escape(s: String): String = buildString {
        for (ch in s) when (ch) {
            '<' -> append("&lt;"); '>' -> append("&gt;"); '&' -> append("&amp;"); '"' -> append("&quot;"); '\'' -> append("&#39;")
            else -> append(ch)
        }
    }

    fun sanitizeColors(input: List<String>, fallback: List<String>): List<String> =
        input.map { it.trim() }.filter { hex.matches(it) }.take(5).ifEmpty { fallback }

    fun render(mood: String, colors: List<String> = emptyList(), energy: Double = 0.5, symbol: String? = null, caption: String? = null): String {
        val m = find(mood)
        val cs = sanitizeColors(colors, m.colors)
        val e = energy.coerceIn(0.05, 1.0)
        val sym = escape((symbol?.takeIf { it.isNotBlank() } ?: m.symbol).take(4))
        val cap = caption?.takeIf { it.isNotBlank() }?.let { escape(it.take(140)) } ?: ""
        val colorArr = cs.joinToString(",") { "\"$it\"" }
        return """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;height:100%;background:#0b0f1a;overflow:hidden;font-family:sans-serif}
canvas{position:fixed;inset:0}#s{position:fixed;top:50%;left:50%;transform:translate(-50%,-60%);font-size:96px;color:#fff;
text-shadow:0 0 30px ${cs[0]};animation:p ${"%.2f".format(java.util.Locale.US, 2.6 - e * 1.8)}s ease-in-out infinite}
#c{position:fixed;bottom:12%;width:100%;text-align:center;color:#fff;opacity:.85;font-size:18px;padding:0 16px;box-sizing:border-box}
@keyframes p{0%,100%{transform:translate(-50%,-60%) scale(1)}50%{transform:translate(-50%,-60%) scale(1.15)}}</style></head>
<body><canvas id="v"></canvas><div id="s">$sym</div><div id="c">$cap</div><script>
const C=[$colorArr],E=$e,M="${m.motion}";const v=document.getElementById('v'),x=v.getContext('2d');
function rs(){v.width=innerWidth;v.height=innerHeight}rs();onresize=rs;
const N=Math.round(40+E*160),P=[];for(let i=0;i<N;i++)P.push({a:Math.random()*6.283,r:Math.random(),s:.2+Math.random()*E*2,z:1+Math.random()*4,c:C[i%C.length],y:Math.random()});
let t=0;function f(){t+=.016;x.fillStyle='rgba(11,15,26,'+(0.12+0.2*(1-E))+')';x.fillRect(0,0,v.width,v.height);
const W=v.width,H=v.height,cx=W/2,cy=H/2,R=Math.min(W,H)*.45;
for(const p of P){let px,py;
if(M=="burst"){p.r+=.004*p.s;if(p.r>1)p.r=0;px=cx+Math.cos(p.a)*p.r*R;py=cy+Math.sin(p.a)*p.r*R}
else if(M=="wave"){p.a+=.002*p.s;px=(p.y*W+t*30*p.s)%W;py=cy+Math.sin(px/60+t+p.a)*R*.4*p.r}
else if(M=="rise"){p.y-=.002*p.s;if(p.y<0)p.y=1;px=cx+Math.sin(t+p.a*3)*R*p.r;py=p.y*H}
else if(M=="fall"){p.y+=.0015*p.s;if(p.y>1)p.y=0;px=p.r*W;py=p.y*H}
else if(M=="spiral"){p.a+=.01*p.s;const rr=((p.r+t*.05*p.s)%1)*R;px=cx+Math.cos(p.a+rr/40)*rr;py=cy+Math.sin(p.a+rr/40)*rr}
else{p.a+=.006*p.s;px=cx+Math.cos(p.a)*p.r*R;py=cy+Math.sin(p.a*1.3)*p.r*R*.7}
x.beginPath();x.fillStyle=p.c;x.shadowBlur=12;x.shadowColor=p.c;x.arc(px,py,p.z,0,6.283);x.fill()}
requestAnimationFrame(f)}f();</script></body></html>"""
    }
}
