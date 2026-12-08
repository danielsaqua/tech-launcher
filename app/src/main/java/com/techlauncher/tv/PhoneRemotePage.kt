package com.techlauncher.tv

/** Página do controle pelo celular (servida pela TV). Sem cifrão no JavaScript: é uma string Kotlin. */
object PhoneRemotePage {
    val HTML = """<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no, viewport-fit=cover">
<meta name="theme-color" content="#0e0905">
<meta name="apple-mobile-web-app-capable" content="yes">
<title>Controle da TV</title>
<style>
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent;user-select:none;-webkit-user-select:none;margin:0}
html,body{overflow-x:hidden}
body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;color:#f5e9dc;background:radial-gradient(120% 80% at 50% 0%,#3a220f 0%,#140b05 55%,#0b0603 100%);min-height:100vh;padding:18px 14px 40px;display:flex;flex-direction:column;align-items:center;gap:18px}
svg{display:block}

/* corpo do controle */
.remote{width:100%;max-width:340px;padding:22px 22px 26px;border-radius:46px;background:linear-gradient(180deg,#2b1b10 0%,#1a100a 60%,#140c07 100%);border:1px solid rgba(255,214,160,.16);box-shadow:0 30px 60px rgba(0,0,0,.65),inset 0 1px 0 rgba(255,255,255,.07),inset 0 -3px 0 rgba(0,0,0,.45)}
.top{display:flex;align-items:center;justify-content:space-between;margin-bottom:22px}
.brand{display:flex;align-items:center;gap:8px;font-size:12px;letter-spacing:2px;color:#ffc46b;font-weight:600}
.led{width:8px;height:8px;border-radius:50%;background:#5cf2b4;box-shadow:0 0 8px #5cf2b4}
.led.off{background:#ff7a5c;box-shadow:0 0 8px #ff7a5c}

/* botão físico */
.k{border:0;color:#f5e9dc;cursor:pointer;background:linear-gradient(180deg,#3b271a,#24170e);box-shadow:0 4px 0 #0c0704,0 7px 14px rgba(0,0,0,.55),inset 0 1px 0 rgba(255,255,255,.09);transition:transform .07s,box-shadow .07s,filter .15s;display:flex;align-items:center;justify-content:center}
.k:active,.k.down{transform:translateY(3px);box-shadow:0 1px 0 #0c0704,0 2px 6px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.06);filter:brightness(1.25)}
.power{width:52px;height:52px;border-radius:50%;background:linear-gradient(180deg,#7a2a1c,#4a170e);color:#ffb4a0}

/* direcional */
.dpad{position:relative;width:236px;height:236px;margin:0 auto 26px;border-radius:50%;background:radial-gradient(circle at 50% 35%,#3b271a,#1c120b 75%);box-shadow:0 6px 0 #0c0704,0 12px 24px rgba(0,0,0,.6),inset 0 1px 0 rgba(255,255,255,.08)}
.dpad .a{position:absolute;width:74px;height:74px;border:0;background:transparent;color:#ffd9a3;font-size:22px;border-radius:50%;cursor:pointer;display:flex;align-items:center;justify-content:center}
.dpad .a:active{background:rgba(255,196,107,.25)}
.dpad .up{left:81px;top:4px}.dpad .dn{left:81px;bottom:4px}.dpad .lf{left:4px;top:81px}.dpad .rt{right:4px;top:81px}
.dpad .ok{position:absolute;border:0;cursor:pointer;left:63px;top:63px;width:110px;height:110px;border-radius:50%;font-size:22px;font-weight:700;letter-spacing:1px;color:#2a1608;background:radial-gradient(circle at 40% 30%,#ffe0a8,#ffc46b 45%,#d98a2b);box-shadow:0 5px 0 #6b3a10,0 10px 20px rgba(0,0,0,.5),inset 0 2px 0 rgba(255,255,255,.4)}
.dpad .ok:active{transform:translateY(3px);box-shadow:0 2px 0 #6b3a10,0 4px 10px rgba(0,0,0,.5)}

/* fileira de botões redondos */
.trio{display:flex;justify-content:space-between;margin-bottom:24px;padding:0 6px}
.cap{display:flex;flex-direction:column;align-items:center;gap:7px;font-size:11px;color:rgba(245,233,220,.7)}
.round{width:62px;height:62px;border-radius:50%}
.round.on{background:linear-gradient(180deg,#8a5a24,#5a3714);color:#fff}

/* volume */
.vol{display:flex;align-items:stretch;height:70px;border-radius:35px;overflow:hidden;margin-bottom:24px;box-shadow:0 4px 0 #0c0704,0 7px 14px rgba(0,0,0,.55)}
.vol .k{flex:1;border-radius:0;box-shadow:inset 0 1px 0 rgba(255,255,255,.09);font-size:30px;font-weight:300}
.vol .k:active,.vol .k.down{transform:none;filter:brightness(1.35)}
.vol .lbl{width:64px;display:flex;align-items:center;justify-content:center;font-size:12px;letter-spacing:2px;font-weight:700;color:#ffc46b;background:linear-gradient(180deg,#2f1f14,#1e130b)}

/* ferramentas */
.tools{display:flex;justify-content:center;gap:34px}
.tools .round{width:52px;height:52px}

/* painéis que abrem */
.sec{display:none;margin-top:18px;padding:14px;border-radius:22px;background:rgba(255,236,210,.06);border:1px solid rgba(255,214,160,.2)}
.sec.show{display:block}
.sec p{font-size:12.5px;color:rgba(245,233,220,.8);margin-bottom:10px;line-height:1.35}
input[type=text]{width:100%;font:inherit;font-size:17px;color:#fff;background:rgba(0,0,0,.35);border:1px solid rgba(255,214,160,.35);border-radius:14px;padding:13px;outline:none}
input[type=text]:focus{border-color:#ffc46b}
input[type=file]{display:none}
.pick{display:block;width:100%;padding:14px;font-size:15px;font-weight:600;text-align:center;border-radius:16px;color:#2a1608;background:linear-gradient(180deg,#ffd38a,#e6a040);box-shadow:0 4px 0 #6b3a10;cursor:pointer}
.pick:active{transform:translateY(3px);box-shadow:0 1px 0 #6b3a10}
.row{display:flex;gap:10px;margin-top:10px}.row .k{flex:1;height:46px;border-radius:14px;font-size:15px}
.msg{font-size:12.5px;color:#ffd9a3;margin-top:10px;min-height:15px;text-align:center}

/* gaveta de apps */
.drawer{width:100%;max-width:340px;padding:18px 16px 20px;border-radius:30px;background:linear-gradient(180deg,#22160d,#150d07);border:1px solid rgba(255,214,160,.14);box-shadow:0 20px 40px rgba(0,0,0,.5)}
.drawer h2{font-size:12px;letter-spacing:2px;color:#ffc46b;font-weight:600;text-align:center;margin-bottom:14px}
.apps{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px 8px;width:100%}
.app{min-width:0;display:flex;flex-direction:column;align-items:center;gap:6px;border:0;background:none;color:#f5e9dc;cursor:pointer;padding:4px 0}
.app img{width:48px;height:48px;border-radius:13px;box-shadow:0 4px 10px rgba(0,0,0,.5);transition:transform .08s}
.app:active img{transform:scale(.9)}
.app span{display:block;width:100%;font-size:10.5px;text-align:center;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:rgba(245,233,220,.85)}
.app{-webkit-touch-callout:none}
.hint2{font-size:11px;color:rgba(245,233,220,.55);text-align:center;margin-top:12px}

/* menu do app (segurar) */
.sheet-bg{position:fixed;inset:0;background:rgba(0,0,0,.55);opacity:0;pointer-events:none;transition:opacity .2s;z-index:10}
.sheet-bg.show{opacity:1;pointer-events:auto}
.sheet{position:fixed;left:50%;bottom:0;width:100%;max-width:420px;transform:translate(-50%,105%);transition:transform .28s cubic-bezier(.2,.8,.2,1);z-index:11;padding:14px 18px calc(22px + env(safe-area-inset-bottom));border-radius:28px 28px 0 0;background:linear-gradient(180deg,#2b1b10,#160d07);border:1px solid rgba(255,214,160,.2);box-shadow:0 -20px 50px rgba(0,0,0,.6)}
.sheet.show{transform:translate(-50%,0)}
.grab{width:44px;height:5px;border-radius:3px;background:rgba(255,214,160,.35);margin:0 auto 14px}
.sh-head{display:flex;align-items:center;gap:14px;margin-bottom:6px}
.sh-head img{width:56px;height:56px;border-radius:15px;box-shadow:0 4px 12px rgba(0,0,0,.5)}
.sh-name{font-size:18px;font-weight:600}
.sh-ver{font-size:12px;color:rgba(245,233,220,.6);margin-top:2px}
.sh-size{font-size:12px;color:#ffd9a3;margin:8px 0 14px;min-height:14px}
.acts{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px}
.act{height:78px;border-radius:18px;flex-direction:column;gap:6px;font-size:12px;padding:6px}
.act .ic{font-size:22px;line-height:1}
.act.danger{background:linear-gradient(180deg,#6a2418,#3f140c);color:#ffc2b0}
.act[disabled]{opacity:.35}
.sh-msg{font-size:13px;color:#ffd9a3;text-align:center;margin-top:12px;min-height:16px}
</style>
</head>
<body>

<div class="remote">
  <div class="top">
    <div class="brand"><span class="led" id="led"></span>SAQUÁ LAUNCHER</div>
    <button class="k power" data-k="power" aria-label="Liga e desliga">
      <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 3v8"/><path d="M6.3 6.8a8 8 0 1 0 11.4 0"/></svg>
    </button>
  </div>

  <div class="dpad">
    <button class="a up" data-k="up" aria-label="Cima">▲</button>
    <button class="a lf" data-k="left" aria-label="Esquerda">◀</button>
    <button class="ok" data-k="ok">OK</button>
    <button class="a rt" data-k="right" aria-label="Direita">▶</button>
    <button class="a dn" data-k="down" aria-label="Baixo">▼</button>
  </div>

  <div class="trio">
    <div class="cap">
      <button class="k round" data-k="back" aria-label="Voltar">
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 14l-5-5 5-5"/><path d="M4 9h10a6 6 0 0 1 0 12h-3"/></svg>
      </button>Voltar
    </div>
    <div class="cap">
      <button class="k round" data-k="home" aria-label="Início">
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linejoin="round"><path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"/></svg>
      </button>Início
    </div>
    <div class="cap">
      <button class="k round" data-sec="sec-type" aria-label="Digitar">
        <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="2" y="6" width="20" height="12" rx="2"/><path d="M6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10"/></svg>
      </button>Digitar
    </div>
  </div>

  <div class="vol">
    <button class="k" data-k="voldown" data-repeat="1" aria-label="Volume menos">−</button>
    <div class="lbl">VOL</div>
    <button class="k" data-k="volup" data-repeat="1" aria-label="Volume mais">+</button>
  </div>

  <div class="tools">
    <div class="cap">
      <button class="k round" data-sec="sec-apk" aria-label="Instalar app">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 8l-9-5-9 5 9 5 9-5z"/><path d="M3 8v8l9 5 9-5V8"/><path d="M12 13v8"/></svg>
      </button>Instalar app
    </div>
    <div class="cap">
      <button class="k round" data-sec="sec-wall" aria-label="Papel de parede">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="9" cy="10" r="2"/><path d="M21 16l-5-5-9 9"/></svg>
      </button>Papel de parede
    </div>
  </div>

  <div class="sec" id="sec-type">
    <p>Abra um campo de texto na TV e escreva aqui.</p>
    <input type="text" id="txt" placeholder="Escreva e toque em Enviar" autocomplete="off" autocapitalize="off">
    <div class="row"><button class="k" id="send">Enviar</button><button class="k" id="bs">⌫</button><button class="k" id="ent">OK ✓</button></div>
    <div class="msg" id="m-type"></div>
  </div>
  <div class="sec" id="sec-apk">
    <p>Escolha um arquivo .apk do celular. A TV abre a instalação: confirme lá com o controle.</p>
    <label class="pick" for="f-apk">Escolher APK</label>
    <input type="file" id="f-apk" accept=".apk,application/vnd.android.package-archive">
    <div class="msg" id="m-apk"></div>
  </div>
  <div class="sec" id="sec-wall">
    <p>Escolha uma foto da galeria. Ela vira o papel de parede da TV na hora.</p>
    <label class="pick" for="f-wall">Escolher foto</label>
    <input type="file" id="f-wall" accept="image/*">
    <div class="msg" id="m-wall"></div>
  </div>
</div>

<div class="drawer">
  <h2>APPS</h2>
  <div class="apps" id="apps"></div>
  <div class="hint2">Toque para abrir · segure para mais opções</div>
</div>

<div class="sheet-bg" id="sheetBg"></div>
<div class="sheet" id="sheet" role="dialog" aria-label="Opções do app">
  <div class="grab"></div>
  <div class="sh-head"><img id="shImg" alt=""><div><div class="sh-name" id="shName"></div><div class="sh-ver" id="shVer"></div></div></div>
  <div class="sh-size" id="shSize"></div>
  <div class="acts">
    <button class="k act" data-a="open"><span class="ic">▶</span>Abrir</button>
    <button class="k act" data-a="close"><span class="ic">✕</span>Fechar</button>
    <button class="k act" data-a="fav" id="shFav"><span class="ic">☆</span>Favorito</button>
    <button class="k act" data-a="cache"><span class="ic">🧹</span>Limpar cache</button>
    <button class="k act" data-a="data"><span class="ic">🗑</span>Limpar dados</button>
    <button class="k act" data-a="details"><span class="ic">ⓘ</span>Detalhes</button>
  </div>
  <div class="acts" style="grid-template-columns:1fr;margin-top:10px">
    <button class="k act danger" data-a="uninstall" id="shUn" style="height:56px;flex-direction:row;font-size:14px"><span class="ic" style="font-size:18px">⊖</span>Desinstalar</button>
  </div>
  <div class="sh-msg" id="shMsg"></div>
</div>

<script>
var T = location.pathname.split('/')[1];
function led(ok){ document.getElementById('led').className = ok ? 'led' : 'led off'; }
function api(p){
  return fetch('/' + T + '/api/' + p, {method:'POST', body:''}).then(function(r){ led(true); return r.json(); })
    .catch(function(){ led(false); return {ok:false}; });
}
// resposta tátil: vibração ao tocar em QUALQUER botão.
// 35 ms (vibrações muito curtas são ignoradas por muitos celulares).
// Se o navegador ainda não liberou a vibração no toque, tenta de novo ao soltar o dedo.
function vib(ms){ try { return navigator.vibrate ? navigator.vibrate(ms) : false; } catch (e) { return false; } }
function buzz(){}
var vibrated = false;
function isBtn(t){ return t && t.closest && t.closest('button, .pick, label'); }
document.addEventListener('pointerdown', function(e){ vibrated = isBtn(e.target) ? vib(35) : true; }, true);
document.addEventListener('pointerup', function(e){ if (!vibrated && isBtn(e.target)) vib(35); vibrated = true; }, true);

document.querySelectorAll('[data-k]').forEach(function(b){
  var k = b.getAttribute('data-k');
  var timer = null;
  function fire(){ buzz(); api('key?k=' + k); }
  if (b.getAttribute('data-repeat')) {
    var start = function(e){ e.preventDefault(); b.classList.add('down'); fire(); timer = setInterval(function(){ vib(25); fire(); }, 220); };
    var stop = function(){ b.classList.remove('down'); if (timer) { clearInterval(timer); timer = null; } };
    b.addEventListener('touchstart', start, {passive:false});
    b.addEventListener('touchend', stop); b.addEventListener('touchcancel', stop);
    b.addEventListener('mousedown', start); b.addEventListener('mouseup', stop); b.addEventListener('mouseleave', stop);
  } else {
    b.addEventListener('click', fire);
  }
});

document.querySelectorAll('[data-sec]').forEach(function(b){
  b.addEventListener('click', function(){
    buzz();
    var id = b.getAttribute('data-sec');
    document.querySelectorAll('.sec').forEach(function(s){ if (s.id !== id) s.classList.remove('show'); });
    document.querySelectorAll('[data-sec]').forEach(function(o){ if (o !== b) o.classList.remove('on'); });
    var open = document.getElementById(id).classList.toggle('show');
    b.classList.toggle('on', open);
    if (open && id === 'sec-type') document.getElementById('txt').focus();
  });
});

var txt = document.getElementById('txt');
function typeMsg(r){ document.getElementById('m-type').textContent = (r && r.ok === false && r.msg) ? r.msg : ''; }
document.getElementById('send').onclick = function(){ buzz(); if (!txt.value) return; fetch('/' + T + '/api/text', {method:'POST', body: txt.value}).then(function(r){ return r.json(); }).then(function(r){ typeMsg(r); if (r.ok) txt.value = ''; }); };
txt.addEventListener('keydown', function(e){ if (e.key === 'Enter') { e.preventDefault(); document.getElementById('send').click(); } });
document.getElementById('bs').onclick = function(){ buzz(); api('backspace').then(typeMsg); };
document.getElementById('ent').onclick = function(){ buzz(); api('enter').then(typeMsg); };

function upload(path, input, msgId){
  var f = input.files && input.files[0]; if (!f) return;
  var m = document.getElementById(msgId);
  var x = new XMLHttpRequest();
  x.open('POST', '/' + T + '/api/' + path);
  x.upload.onprogress = function(e){ if (e.lengthComputable) m.textContent = 'Enviando… ' + Math.round(e.loaded * 100 / e.total) + '%'; };
  x.onload = function(){ try { m.textContent = JSON.parse(x.responseText).msg || 'Pronto!'; } catch (err) { m.textContent = 'Pronto!'; } input.value = ''; };
  x.onerror = function(){ m.textContent = 'Falha no envio. Confira o Wi-Fi.'; };
  m.textContent = 'Enviando… 0%';
  x.send(f);
}
document.getElementById('f-apk').addEventListener('change', function(){ upload('install', this, 'm-apk'); });
document.getElementById('f-wall').addEventListener('change', function(){ upload('wallpaper', this, 'm-wall'); });

// ---------- menu do app (segurar) ----------
var curPkg = null;
function closeSheet(){ document.getElementById('sheet').classList.remove('show'); document.getElementById('sheetBg').classList.remove('show'); curPkg = null; }
document.getElementById('sheetBg').onclick = closeSheet;
function openSheet(a){
  curPkg = a.pkg;
  vib(50);
  document.getElementById('shImg').src = '/' + T + '/icon/' + a.pkg;
  document.getElementById('shName').textContent = a.label;
  document.getElementById('shVer').textContent = '';
  document.getElementById('shSize').textContent = 'Carregando…';
  document.getElementById('shMsg').textContent = '';
  document.getElementById('sheet').classList.add('show'); document.getElementById('sheetBg').classList.add('show');
  api('appinfo?pkg=' + encodeURIComponent(a.pkg)).then(function(r){
    if (curPkg !== a.pkg) return;
    document.getElementById('shVer').textContent = r.version ? 'Versão ' + r.version : '';
    document.getElementById('shSize').textContent = r.sizes || 'Tamanho indisponível (libere com o comando de configuração).';
    setFav(!!r.fav);
    var un = document.getElementById('shUn');
    un.disabled = !!r.system;
    un.lastChild.textContent = r.system ? 'App do sistema (não desinstala)' : 'Desinstalar';
  });
}
function setFav(on){ var b = document.getElementById('shFav'); b.firstChild.textContent = on ? '★' : '☆'; b.lastChild.textContent = on ? 'Tirar favorito' : 'Favorito'; }
document.querySelectorAll('.act[data-a]').forEach(function(b){
  b.addEventListener('click', function(){
    if (!curPkg || b.disabled) return;
    var a = b.getAttribute('data-a');
    api('appaction?pkg=' + encodeURIComponent(curPkg) + '&a=' + a).then(function(r){
      document.getElementById('shMsg').textContent = r.msg || '';
      if (a === 'fav' && typeof r.fav === 'boolean') setFav(r.fav);
      if (a === 'open' || a === 'uninstall') setTimeout(closeSheet, 700);
    });
  });
});

api('apps').then(function(r){
  var box = document.getElementById('apps');
  (r.apps || []).forEach(function(a){
    var b = document.createElement('button'); b.className = 'app';
    var img = document.createElement('img'); img.src = '/' + T + '/icon/' + a.pkg; img.alt = ''; img.loading = 'lazy';
    var s = document.createElement('span'); s.textContent = a.label;
    b.appendChild(img); b.appendChild(s);
    // toque = abrir; segurar meio segundo = menu
    var hold = null, held = false;
    function down(){ held = false; hold = setTimeout(function(){ held = true; openSheet(a); }, 500); }
    function up(){ if (hold) { clearTimeout(hold); hold = null; } }
    b.addEventListener('pointerdown', down);
    b.addEventListener('pointerup', up); b.addEventListener('pointerleave', up); b.addEventListener('pointercancel', up);
    b.addEventListener('contextmenu', function(e){ e.preventDefault(); });
    b.onclick = function(){ if (held) { held = false; return; } api('launch?pkg=' + encodeURIComponent(a.pkg)); };
    box.appendChild(b);
  });
});
setInterval(function(){ api('status'); }, 5000);
</script>
</body>
</html>
"""
}
