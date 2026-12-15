package uz.m1.browser

import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject

/** Sahifadagi bosilgan joyda topilgan narsalar. */
class PageFind(val kind: Kind, val url: String, val label: String) { enum class Kind { IMAGE, VIDEO, LIVE_VIDEO, MODEL, LINK, NOTE } }

object Media {
    /** (u, v) — sahifa ko'rinishining 0..1 nuqtasi. */
    fun inspect(web: WebView, u: Float, v: Float, done: (List<PageFind>) -> Unit) = run(web, """
        var x=$u*innerWidth,y=$v*innerHeight,out=[],seen={};
        function add(k,s,t){if(s&&!seen[k+s]){seen[k+s]=1;out.push({k:k,u:String(s),t:String(t||'').slice(0,80)})}}
        var list=document.elementsFromPoint?document.elementsFromPoint(x,y):[];
        list.forEach(function(e){look(e)});
        var a=list[0]&&list[0].closest?list[0].closest('a[href]'):null; if(a)add(/\.glb(\?|$)/i.test(a.href)?'MODEL':'LINK',a.href,a.textContent.trim());
    """, done)

    /** Sahifadagi hamma video va 3D modellar. */
    fun scan(web: WebView, done: (List<PageFind>) -> Unit) = run(web, """
        var out=[],seen={};
        function add(k,s,t){if(s&&!seen[k+s]){seen[k+s]=1;out.push({k:k,u:String(s),t:String(t||'').slice(0,80)})}}
        document.querySelectorAll('video,model-viewer').forEach(look);
        document.querySelectorAll('a[href]').forEach(function(a){if(/\.glb(\?|$)/i.test(a.href))add('MODEL',a.href,a.textContent.trim())});
        Array.from(document.images).filter(function(i){return i.naturalWidth>200&&i.naturalHeight>150}).slice(0,20).forEach(look);
    """, done)

    private fun run(web: WebView, body: String, done: (List<PageFind>) -> Unit) {
        val script = """(function(){try{
            function look(e){var n=e.tagName;
              if(n==='VIDEO'){var s=e.currentSrc||e.src;var direct=/^https?:/.test(s)&&!e.mediaKeys; add(direct?'VIDEO':'LIVE_VIDEO',direct?s:location.href,document.title)}
              else if(n==='IMG')add('IMAGE',e.currentSrc||e.src,e.alt);
              else if(n==='MODEL-VIEWER'&&e.getAttribute('src'))add('MODEL',new URL(e.getAttribute('src'),location.href).href,e.getAttribute('alt'));
              else{var b=getComputedStyle(e).backgroundImage.match(/^url\(["']?(https?:[^"')]+)/);if(b&&e.clientWidth<innerWidth*.95)add('IMAGE',b[1],'')}}
            $body
            return JSON.stringify(out)}catch(e){return '[]'}})()"""
        web.evaluateJavascript(script) { r ->
            val list = runCatching {
                val a = JSONArray(JSONArray("[$r]").getString(0))
                List(a.length()) { i -> a.getJSONObject(i).let { PageFind(PageFind.Kind.valueOf(it.getString("k")), it.getString("u"), it.getString("t")) } }
            }.getOrDefault(emptyList())
            done(list.filter { it.url.startsWith("http") || (it.kind == PageFind.Kind.IMAGE && it.url.startsWith("data:image/")) })
        }
    }

    /** Yaqin atrofdagi bosiladigan narsaga tortilgan nuqta (0..1). Topilmasa o'sha nuqtaning o'zi. */
    fun snap(web: WebView, u: Float, v: Float, done: (Float, Float) -> Unit) {
        var sent = false
        // Sahifa band bo'lsa kutib o'tirmaydi.
        web.postDelayed({ if (!sent) { sent = true; done(u, v) } }, 90)
        web.evaluateJavascript("""(function(){try{var W=innerWidth,H=innerHeight,x=$u*W,y=$v*H,q='a[href],button,input,textarea,select,summary,label,video,[role=button],[role=link],[role=tab],[role=menuitem],[onclick],[contenteditable=true]';
            function hit(a,b){var e=document.elementFromPoint(a,b);return e&&e.closest?e.closest(q):null}
            if(hit(x,y))return [x/W,y/H];
            for(var r=8;r<=34;r+=8)for(var k=0;k<8;k++){var a=x+Math.cos(k*.785)*r,b=y+Math.sin(k*.785)*r;if(hit(a,b)){return [a/W,b/H]}}
            return [x/W,y/H]}catch(e){return null}})()""") { r ->
            if (!sent) { sent = true; val p = runCatching { JSONArray(r).let { it.getDouble(0).toFloat() to it.getDouble(1).toFloat() } }.getOrNull() ?: (u to v); done(p.first, p.second) }
        }
    }

    /** Hozir yozish maydoni tanlanganmi. */
    fun editing(web: WebView, done: (Boolean) -> Unit) = web.evaluateJavascript("(function(){var e=document.activeElement;while(e&&e.shadowRoot&&e.shadowRoot.activeElement)e=e.shadowRoot.activeElement;return !!e&&(e.isContentEditable||e.tagName=='TEXTAREA'||e.tagName=='IFRAME'||e.tagName=='INPUT'&&!/button|checkbox|radio|submit|range|color|file|image|reset/.test(e.type))})()") { done(it == "true") }

    fun insert(web: WebView, text: String) = web.evaluateJavascript("document.execCommand('insertText',false,${JSONObject.quote(text)})", null)

    /** Sahifaning asosiy matni va tili. */
    fun text(web: WebView, done: (String, String) -> Unit) = web.evaluateJavascript("(function(){var s=String(getSelection());var e=document.querySelector('article,main,[role=main]')||document.body;return [document.documentElement.lang||'',(s.length>20?s:e.innerText).replace(/\\s*\\n\\s*/g,'. ').slice(0,30000)]})()") { r ->
        val a = runCatching { JSONArray(r) }.getOrNull(); done(a?.optString(0).orEmpty(), a?.optString(1).orEmpty())
    }

    fun save(context: android.content.Context, b: android.graphics.Bitmap): Boolean {
        val v = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "3D-M1-${System.currentTimeMillis()}.jpg"); put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (android.os.Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/3D M1")
        }
        val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
        return context.contentResolver.openOutputStream(uri)!!.use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
    }

    /** Rasm yoki video uchun faqat o'zidan iborat sahifa. */
    fun page(f: PageFind): String {
        val src = escape(f.url)
        val tag = if (f.kind == PageFind.Kind.VIDEO) "<video src=\"$src\" controls autoplay playsinline loop></video>" else "<img src=\"$src\" alt=\"\">"
        return "<!doctype html><meta name=viewport content=\"width=device-width,initial-scale=1\"><title>${escape(f.label.ifBlank { if (f.kind == PageFind.Kind.VIDEO) "Video" else "Rasm" })}</title>" +
            "<style>html,body{margin:0;height:100%;background:#0E1116;display:flex;align-items:center;justify-content:center}img,video{max-width:100%;max-height:100vh;width:100%;height:100%;object-fit:contain}</style>$tag"
    }

    fun note(text: String) = "<!doctype html><meta name=viewport content=\"width=device-width,initial-scale=1\"><title>Eslatma</title><style>body{margin:0;background:#FFF1C9;color:#33290F;font:19px/1.5 sans-serif}div{min-height:96vh;padding:16px;outline:0;white-space:pre-wrap}</style><div id=n contenteditable=true>${escape(text)}</div>"

    /** Oqimli video: sahifa yangi oynada ochiladi va unda faqat video qoldiriladi. */
    const val ISOLATE = """(function(){var n=0,t=setInterval(function(){var v=Array.from(document.querySelectorAll('video')).sort(function(a,b){return b.clientWidth*b.clientHeight-a.clientWidth*a.clientHeight})[0];
        if(v&&v.readyState>0){clearInterval(t);var e=v;while(e&&e!==document.body){Array.from(e.parentNode.children).forEach(function(c){if(c!==e&&!/^(SCRIPT|STYLE|LINK)$/.test(c.tagName))c.style.setProperty('visibility','hidden','important')});
        e.style.setProperty('transform','none','important');e.style.setProperty('overflow','visible','important');e=e.parentNode}
        v.style.cssText+=';position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;object-fit:contain!important;z-index:2147483647!important;background:#000!important;visibility:visible!important';v.controls=true;document.body.style.setProperty('overflow','hidden','important');v.play()}
        if(++n>60)clearInterval(t)},250)})()"""

    private fun escape(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}

/** Saqlangan ish maydoni: oynalar va ularning fazodagi joyi (kameraga nisbatan). */
class Workspace(val name: String, val items: List<Item>) {
    class Item(val url: String, val title: String, val pose: uz.m1.core.Pose, val w: Float, val h: Float, val scale: Float, val locked: Boolean, val group: Int)

    fun json(): JSONObject = JSONObject().put("n", name).put("i", JSONArray(items.map { i ->
        JSONObject().put("u", i.url).put("t", i.title).put("w", i.w.toDouble()).put("h", i.h.toDouble()).put("s", i.scale.toDouble()).put("l", i.locked).put("g", i.group)
            .put("p", JSONArray(listOf(i.pose.pos.x, i.pose.pos.y, i.pose.pos.z, i.pose.rot.x, i.pose.rot.y, i.pose.rot.z, i.pose.rot.w).map { it.toDouble() }))
    }))

    companion object {
        fun from(o: JSONObject): Workspace {
            val a = o.getJSONArray("i")
            return Workspace(o.getString("n"), List(a.length()) { k ->
                val i = a.getJSONObject(k); val p = i.getJSONArray("p"); fun f(n: Int) = p.getDouble(n).toFloat()
                Item(i.getString("u"), i.getString("t"), uz.m1.core.Pose(uz.m1.core.Vec3(f(0), f(1), f(2)), uz.m1.core.Quat(f(3), f(4), f(5), f(6)).normalized()),
                    i.getDouble("w").toFloat(), i.getDouble("h").toFloat(), i.getDouble("s").toFloat(), i.getBoolean("l"), i.getInt("g"))
            })
        }
    }
}

enum class Command(val title: String) {
    MENU("Kaft menyusi"), LAYOUT("Joylashuvni almashtirish"), PREV_TAB("Oldingi oyna"), VOLUME_UP("Ovozni balandlatish"), VOLUME_DOWN("Ovozni pasaytirish"), MUTE("Ovozni o‘chirish/yoqish"),
    PLAY_PAUSE("Video: to‘xtatish/davom"), PAUSE("Videoni to‘xtatish"), PLAY("Videoni davom ettirish"), KEYBOARD("Havo klaviaturasi"), VOICE("Ovozli yozish"), READ("Sahifani o‘qib berish"), GAMES("O‘yinlar"), SHOW_ALL("Hamma tablarni fazoga chiqarish"), SHOT("Sahna surati"),
    NONE("Hech narsa"), BACK("Orqaga"), FORWARD("Oldinga"), SCROLL_DOWN("Sahifani pastga varaqlash"), SCROLL_UP("Sahifani yuqoriga varaqlash"),
    RELOAD("Qayta yuklash"), HOME("Bosh sahifa"), NEW_TAB("Yangi oyna"), NEXT_TAB("Keyingi oyna"), ARRANGE("Oynalarni yoyish"), SWITCH("2D / 3D almashtirish"), UNDO("Oxirgi harakatni bekor qilish"),
}
