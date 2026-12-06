package com.venice.predictor

object Hook {
    const val BRIDGE = "AndroidBridge"

    const val AUTH_WATCH = """
    (function(){
      if (window.__aw) return; window.__aw = 1;
      var t = setInterval(function(){
        try {
          var tok = localStorage.getItem('token') || localStorage.getItem('user');
          if (tok) { AndroidBridge.onEvent('auth', '1'); clearInterval(t); }
        } catch(e){}
      }, 1000);
    })();
    """

    const val FIND_GAME = """
    (function(){
      var done = false;
      function go(){
        var f = document.querySelectorAll('iframe');
        for (var i=0;i<f.length;i++){
          var s = f[i].src || f[i].getAttribute('data-src') || '';
          if (/1xgames|fortune|crystal|game/i.test(s)) {
            if (done) return true;
            done = true;
            AndroidBridge.onEvent('url', s);
            return true;
          }
        }
        return false;
      }
      go();
      setInterval(go, 1500);
    })();
    """

    const val GAME_HOOK = """
    (function(){
      if (window.__gh) return; window.__gh = 1;
      var G = window.__GAME || 'apple';

      function send(t,d){ try{ AndroidBridge.onEvent(t, String(d).slice(0,6000)); }catch(e){} }

      var of = window.fetch;
      if (of) window.fetch = function(){
        var a = arguments, u = (a[0] && a[0].url) || a[0];
        return of.apply(this, a).then(function(r){
          if (/game|result|history|bet|spin/i.test(u)) r.clone().text().then(function(t){ send('net', t); }).catch(function(){});
          return r;
        });
      };

      var OW = window.WebSocket;
      if (OW) {
        window.WebSocket = function(u,p){
          var ws = new OW(u,p);
          ws.addEventListener('message', function(e){ send('ws', e.data); });
          return ws;
        };
        window.WebSocket.prototype = OW.prototype;
        for (var k in OW) { try { window.WebSocket[k] = OW[k]; } catch(e){} }
      }

      function grid(n){
        var all = document.querySelectorAll('div,ul,section,table');
        for (var i=0;i<all.length;i++){
          var e = all[i], k = e.children;
          if (k.length !== n) continue;
          var ok = 0;
          for (var j=0;j<k.length;j++) if (k[j].children.length >= n) ok++;
          if (ok >= n-1 && e.offsetHeight > 60) return e;
        }
        return null;
      }
      function isBad(c){
        var im = c.querySelector('img');
        var s = ((c.className||'') + ' ' + ((im && (im.src || im.getAttribute('data-src')))||'') + ' ' + (c.getAttribute('data-state')||'')).toLowerCase();
        return /rotten|bad|poison|dead|bomb|loser|eaten|black|dark/.test(s);
      }
      function sym(c){
        var im = c.querySelector('img');
        var s = (im && (im.src || im.getAttribute('data-src'))) || (c.className||'') || (c.textContent||'');
        s = String(s);
        var h = 0;
        for (var i=0;i<s.length;i++) h = (h*31 + s.charCodeAt(i)) % 100003;
        return String(h % 9);
      }
      function snap(){
        if (G === 'crystal'){
          var g = grid(3); if (!g) return '';
          var out = [];
          for (var i=0;i<g.children.length;i++){
            var cs = g.children[i].children, r = '';
            for (var j=0;j<cs.length;j++) r += sym(cs[j]);
            out.push(r);
          }
          return out.join('|');
        }
        var a = grid(5); if (!a) return '';
        var o = [];
        for (var i=0;i<a.children.length;i++){
          var c2 = a.children[i].children, r2 = '';
          for (var j=0;j<c2.children.length;j++) r2 += isBad(c2[j]) ? 'X' : 'o';
          o.push(r2);
        }
        return o.join('|');
      }

      var prev = '';
      setInterval(function(){
        var s = snap();
        if (s && s !== prev) { prev = s; send('round', s); }
      }, 1000);
    })();
    """
}
