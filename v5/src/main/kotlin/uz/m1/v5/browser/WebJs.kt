package uz.m1.v5.browser

import org.json.JSONObject

/**
 * Sahifani ovoz va ishora bilan boshqarish uchun JavaScript. Hammasi umumiy (har qanday saytda),
 * YouTube uchun qo'shimcha tanlovchilar bor. Natija qisqa satr: "ok", "none" va h.k.
 */
object WebJs {
    private fun q(s: String) = JSONObject.quote(s)

    private const val VIDEO = "var v=[].slice.call(document.querySelectorAll('video,audio')).sort(function(a,b){return (b.clientWidth*b.clientHeight)-(a.clientWidth*a.clientHeight)})[0];"

    fun toggle() = "(function(){$VIDEO if(!v)return 'none'; if(v.paused){v.play();return 'play'} v.pause();return 'pause'})()"
    fun play() = "(function(){$VIDEO if(!v)return 'none'; v.play();return 'play'})()"
    fun pause() = "(function(){$VIDEO if(!v)return 'none'; v.pause();return 'pause'})()"
    fun seek(sec: Int) = "(function(){$VIDEO if(!v)return 'none'; v.currentTime=Math.max(0,v.currentTime+($sec));return 'ok'})()"
    fun hasMedia() = "(function(){$VIDEO return v?'yes':'no'})()"

    fun next() = """(function(){var b=document.querySelector('.ytp-next-button,.player-controls-next-button,button[aria-label*="Next"],button[aria-label*="Keyingi"],[aria-label*="next" i]');
        if(b){b.click();return 'ok'} return 'none'})()"""
    fun previous() = """(function(){var b=document.querySelector('.ytp-prev-button,button[aria-label*="Previous"],button[aria-label*="Oldingi"]');
        if(b){b.click();return 'ok'} history.back(); return 'back'})()"""

    fun scroll(pages: Float) = "(function(){window.scrollBy({top:window.innerHeight*$pages,behavior:'smooth'});return 'ok'})()"

    /** Matni bo'yicha bosiladigan elementni topib bosadi; [nth] — tartib raqami (1 dan), bo'lsa. */
    fun clickText(text: String, nth: Int?) = """(function(t,n){
        function vis(e){var r=e.getBoundingClientRect();return r.width>4&&r.height>4&&r.bottom>0&&r.top<innerHeight*3}
        var items=[].slice.call(document.querySelectorAll('a,button,[role=button],[role=link],input[type=submit],summary,h3')).filter(vis);
        var pick=null;
        if(n){var vids=[].slice.call(document.querySelectorAll('a[href*="watch"],a#video-title,a[href*="/shorts/"],a[href*="/p/"],a[href*="/reel/"]')).filter(vis);
          var seen={};vids=vids.filter(function(a){if(seen[a.href])return false;seen[a.href]=1;return true});
          pick=(t&&t.indexOf('video')<0)?null:vids[n-1]; if(!pick)pick=items[n-1];}
        if(!pick&&t){t=t.toLowerCase();pick=items.find(function(e){return (e.innerText||e.value||e.getAttribute('aria-label')||'').toLowerCase().indexOf(t)>=0});}
        if(!pick)return 'none';
        pick.scrollIntoView({block:'center'});pick.click();return 'ok'})(${q(text)},${nth ?: "null"})"""

    /** Fokusdagi (yoki birinchi) matn maydoniga yozadi. */
    fun type(text: String) = """(function(s){var e=document.activeElement;
        if(!e||!(e.isContentEditable||/input|textarea/i.test(e.tagName))){e=document.querySelector('input[type=search],input[type=text],input:not([type]),textarea,[contenteditable=true]');}
        if(!e)return 'none'; e.focus();
        if(e.isContentEditable){document.execCommand('insertText',false,s);}
        else{var p=Object.getOwnPropertyDescriptor(e.__proto__,'value');var v=(e.value||'')+s;if(p&&p.set)p.set.call(e,v);else e.value=v;}
        e.dispatchEvent(new Event('input',{bubbles:true}));return 'ok'})(${q(text)})"""

    fun submit() = """(function(){var e=document.activeElement;if(!e)return 'none';
        var f=e.form; if(f){if(f.requestSubmit)f.requestSubmit();else f.submit();return 'ok'}
        e.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',code:'Enter',keyCode:13,bubbles:true}));return 'ok'})()"""

    fun clearField() = """(function(){var e=document.activeElement;if(!e||!/input|textarea/i.test(e.tagName))return 'none';
        e.value='';e.dispatchEvent(new Event('input',{bubbles:true}));return 'ok'})()"""

    private val ordinals = mapOf(
        "birinchi" to 1, "ikkinchi" to 2, "uchinchi" to 3, "to'rtinchi" to 4, "beshinchi" to 5,
        "oltinchi" to 6, "yettinchi" to 7, "sakkizinchi" to 8, "to'qqizinchi" to 9, "o'ninchi" to 10,
    )

    /** "birinchi video" → (video, 1). */
    fun ordinal(text: String): Pair<String, Int?> {
        val words = text.split(' ')
        val n = words.firstNotNullOfOrNull { w -> ordinals.entries.firstOrNull { w.startsWith(it.key) }?.value }
            ?: words.firstNotNullOfOrNull { w -> w.removeSuffix("-").takeIf { it.endsWith("-chi") || it.all(Char::isDigit) }?.filter(Char::isDigit)?.toIntOrNull() }
        val rest = words.filter { w -> ordinals.keys.none { w.startsWith(it) } }.joinToString(" ")
        return rest to n
    }
}
