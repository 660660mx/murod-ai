package com.murodai.app.buildx.browser

import org.json.JSONArray
import org.json.JSONObject

enum class ActionType { NAVIGATE, READ, SNAPSHOT, CLICK, TYPE, SELECT, SCROLL, SUBMIT, EXTRACT, SCREENSHOT, DOWNLOAD }
enum class Decision { ALLOW, CONFIRM, DENY }

/** Sahifadagi bitta interaktiv element (DOM + accessibility ma'lumoti). */
data class PageElement(
    val id: Int,
    val tag: String,
    val role: String,
    val type: String,
    val label: String,
    val href: String?,
    val inForm: Boolean,
    val formHasPassword: Boolean,
)

/** OMEGA 7.4: har bir harakat — ID, nishon, amal, ruxsat qarori, natija, dalil, vaqt. */
data class ActionRecord(
    val id: Long,
    val type: ActionType,
    val target: String,
    val decision: Decision,
    val reason: String,
    val result: String,
    val ok: Boolean,
    val url: String,
    val time: Long,
)

/**
 * Brauzer agentining xavfsizlik siyosati (OMEGA 7.5). Sahifa matni hech qachon bu qarorni o'zgartira olmaydi.
 *  - parol maydoniga agent yozmaydi (DENY) — foydalanuvchi o'zi kiritadi;
 *  - xarid, to'lov, o'chirish, nashr, yuborish, hisob sozlamalari → tasdiq (CONFIRM);
 *  - fayl yuklash → tasdiq; faqat http(s) manzillar.
 */
object ActionPolicy {
    private val risky = Regex(
        "(?i)(buy|purchase|checkout|pay\\b|payment|order|subscribe|delete|remove|publish|post\\b|send|submit|transfer|confirm|sign ?up|" +
            "sotib|to'lov|tolov|to‘lov|xarid|buyurtma|o'chir|ochir|yubor|nashr|tasdiqla|obuna|" +
            "купить|оплат|заказ|удалить|отправить|опубликов|подтверд|подписат)",
    )

    fun decide(type: ActionType, el: PageElement?, url: String, text: String = ""): Pair<Decision, String> {
        if (type == ActionType.NAVIGATE) {
            val ok = url.startsWith("https://") || url.startsWith("http://")
            return if (ok) Decision.ALLOW to "oddiy navigatsiya" else Decision.DENY to "faqat http(s) manzillar"
        }
        if (type in setOf(ActionType.READ, ActionType.SNAPSHOT, ActionType.SCROLL, ActionType.EXTRACT, ActionType.SCREENSHOT)) return Decision.ALLOW to "faqat o'qish"
        if (type == ActionType.DOWNLOAD) return Decision.CONFIRM to "fayl yuklab olish"
        if (el == null) return Decision.DENY to "element topilmadi"
        if (type == ActionType.TYPE && (el.type == "password" || Regex("(?i)parol|password|пароль|pin|cvv|card").containsMatchIn(el.label)))
            return Decision.DENY to "maxfiy maydon — faqat foydalanuvchi o'zi kiritadi"
        if (el.type == "file") return Decision.CONFIRM to "fayl yuklash"
        if (type == ActionType.SUBMIT || (type == ActionType.CLICK && (el.type == "submit" || (el.tag == "button" && el.inForm)))) {
            return if (el.formHasPassword) Decision.CONFIRM to "kirish/hisob formasi yuborilmoqda" else if (risky.containsMatchIn(el.label + " " + text)) Decision.CONFIRM to "qaytarib bo'lmaydigan amal bo'lishi mumkin" else Decision.ALLOW to "forma yuborish"
        }
        if (risky.containsMatchIn(el.label)) return Decision.CONFIRM to "«${el.label.take(40)}» — xavfli amal bo'lishi mumkin"
        return Decision.ALLOW to "oddiy amal"
    }

    fun parseElements(json: String): List<PageElement> {
        val a = JSONArray(json)
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
            PageElement(
                o.optInt("i"), o.optString("tag"), o.optString("role"), o.optString("type"), o.optString("l"),
                o.optString("h").takeIf { it.isNotBlank() }, o.optBoolean("f"), o.optBoolean("p"),
            )
        }
    }

    /** AI'ga beriladigan qisqa sahifa xaritasi. */
    fun describe(els: List<PageElement>, max: Int = 80): String = els.take(max).joinToString("\n") { e ->
        "[${e.id}] ${e.role.ifBlank { e.tag }}${if (e.type.isNotBlank()) "(" + e.type + ")" else ""}: ${e.label.take(80)}${e.href?.let { " → " + it.take(80) } ?: ""}"
    }

    /** AI rejalashtiruvchi javobi: {"action":"click","id":12,"text":"...","url":"...","done":false,"answer":"..."} */
    data class Planned(val type: ActionType?, val elementId: Int?, val text: String, val url: String, val done: Boolean, val answer: String)

    fun parsePlan(json: JSONObject?): Planned? {
        json ?: return null
        val t = when (json.optString("action").lowercase()) {
            "click" -> ActionType.CLICK; "type" -> ActionType.TYPE; "select" -> ActionType.SELECT; "scroll" -> ActionType.SCROLL
            "navigate", "open" -> ActionType.NAVIGATE; "read", "extract" -> ActionType.READ; "submit" -> ActionType.SUBMIT; else -> null
        }
        return Planned(t, if (json.has("id")) json.optInt("id") else null, json.optString("text"), json.optString("url"),
            json.optBoolean("done"), json.optString("answer"))
    }
}

/** WebView ichida bajariladigan skriptlar. Elementlarga data-murod-id beriladi — keyingi harakatlar shu ID bo'yicha. */
object BrowserScripts {
    val SNAPSHOT = """
(function(){
  var sel='a[href],button,input,select,textarea,[role=button],[role=link],[role=tab],[role=menuitem],[onclick],summary,label[for]';
  var els=document.querySelectorAll(sel), out=[], n=0;
  function vis(e){ var r=e.getBoundingClientRect(); var s=getComputedStyle(e); return r.width>1&&r.height>1&&s.visibility!=='hidden'&&s.display!=='none'; }
  function lab(e){ var t=e.getAttribute('aria-label')||e.innerText||e.value||e.placeholder||e.title||e.name||e.alt||''; if(!t&&e.id){var l=document.querySelector('label[for="'+e.id+'"]'); if(l) t=l.innerText;} return (t||'').replace(/\s+/g,' ').trim().slice(0,120); }
  for(var i=0;i<els.length&&n<150;i++){ var e=els[i]; if(!vis(e)) continue; n++; e.setAttribute('data-murod-id', n);
    var f=e.form||e.closest('form'); out.push({i:n,tag:e.tagName.toLowerCase(),role:e.getAttribute('role')||'',type:(e.type||'').toLowerCase(),l:lab(e),h:e.href||'',f:!!f,p:!!(f&&f.querySelector('input[type=password]'))}); }
  return JSON.stringify(out);
})()
""".trimIndent()

    fun click(id: Int) = "(function(){var e=document.querySelector('[data-murod-id=\"$id\"]');if(!e)return 'yo\\'q';e.scrollIntoView({block:'center'});e.click();return 'ok';})()"

    fun type(id: Int, text: String): String {
        val v = JSONObject.quote(text)
        return "(function(){var e=document.querySelector('[data-murod-id=\"$id\"]');if(!e)return 'yo\\'q';e.focus();" +
            "var p=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(e),'value');if(p&&p.set)p.set.call(e,$v);else e.value=$v;" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));return 'ok';})()"
    }

    fun select(id: Int, value: String): String {
        val v = JSONObject.quote(value)
        return "(function(){var e=document.querySelector('[data-murod-id=\"$id\"]');if(!e||!e.options)return 'yo\\'q';" +
            "for(var i=0;i<e.options.length;i++){if(e.options[i].text.trim()===$v||e.options[i].value===$v){e.selectedIndex=i;e.dispatchEvent(new Event('change',{bubbles:true}));return 'ok';}}return 'variant topilmadi';})()"
    }

    fun submit(id: Int) = "(function(){var e=document.querySelector('[data-murod-id=\"$id\"]');var f=e&&(e.form||e.closest('form'));if(!f)return 'forma yo\\'q';if(f.requestSubmit)f.requestSubmit();else f.submit();return 'ok';})()"

    const val SCROLL_DOWN = "(function(){window.scrollBy(0,Math.round(window.innerHeight*0.8));return String(Math.round(window.scrollY));})()"
    const val READ_TEXT = "(function(){var r=document.querySelector('article')||document.querySelector('main')||document.body;return (document.title+'\\n'+(r?r.innerText:'')).slice(0,20000);})()"
    const val PAGE_INFO = "(function(){return JSON.stringify({t:document.title,u:location.href,h:document.documentElement.outerHTML.length,f:document.forms.length,i:document.images.length,l:document.links.length});})()"
    const val SOURCE = "(function(){return document.documentElement.outerHTML.slice(0,200000);})()"
}
