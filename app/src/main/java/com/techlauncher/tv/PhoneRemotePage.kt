package com.techlauncher.tv

/** Página do controle pelo celular (servida pela TV). Sem cifrão no JavaScript: é uma string Kotlin. */
object PhoneRemotePage {
    val HTML = """<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
<meta name="theme-color" content="#24140a">
<title>Controle da TV</title>
<style>
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent;user-select:none;-webkit-user-select:none}
body{margin:0;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;color:#fff;background:radial-gradient(circle at 50% 0%,#5a3214 0%,#24140a 55%,#140a04 100%);min-height:100vh;padding:20px 18px 40px}
button{font:inherit;color:#fff;border:1px solid rgba(255,214,160,.45);background:rgba(255,240,220,.12);border-radius:20px;cursor:pointer;transition:transform .08s,background .15s}
button:active{transform:scale(.93);background:rgba(255,196,107,.55)}
.pad{position:relative;width:300px;height:300px;margin:6px auto 22px;border-radius:50%;background:radial-gradient(circle at 35% 30%,rgba(255,240,215,.2),rgba(90,50,20,.35));border:2px solid rgba(255,214,160,.55);box-shadow:0 0 50px rgba(255,160,60,.25)}
.pad button{position:absolute;width:92px;height:92px;border-radius:50%;font-size:30px;padding:0;background:rgba(255,240,220,.08)}
.pad .u{left:104px;top:6px}.pad .d{left:104px;bottom:6px}.pad .l{left:6px;top:104px}.pad .r{right:6px;top:104px}
.pad .ok{left:90px;top:90px;width:120px;height:120px;background:rgba(255,196,107,.35);border:2px solid #ffc46b;font-size:26px;font-weight:700}
.corner{display:flex;justify-content:space-between;max-width:340px;margin:-6px auto 18px}
.corner button{padding:12px 18px;font-size:15px;border-radius:16px}
.vol{display:flex;gap:14px;max-width:340px;margin:0 auto 14px}
.vol button{flex:1;height:76px;font-size:22px;font-weight:700;letter-spacing:.5px}
.power{display:block;width:100%;max-width:340px;margin:0 auto 26px;height:68px;font-size:19px;font-weight:700;background:rgba(255,110,80,.22);border-color:rgba(255,140,110,.7)}
h2{font-size:14px;color:#ffd9a3;margin:0 0 12px;font-weight:600;letter-spacing:.4px;text-align:center}
.apps{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;max-width:420px;margin:0 auto}
.app{display:flex;flex-direction:column;align-items:center;gap:6px;padding:10px 4px;font-size:11px;text-align:center;border-radius:16px}
.app img{width:46px;height:46px;border-radius:12px}
.app span{display:block;width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.st{text-align:center;font-size:12px;color:#ffd9a3;margin-bottom:10px;min-height:15px}
.tools{display:flex;gap:10px;max-width:420px;margin:0 auto 14px}
.tools button{flex:1;padding:12px 6px;font-size:13px;border-radius:16px}
.tools button.on{background:rgba(255,196,107,.4);border-color:#ffc46b}
.sec{display:none;max-width:420px;margin:0 auto 22px;padding:16px;border-radius:20px;background:linear-gradient(160deg,rgba(255,236,210,.14),rgba(60,34,15,.35));border:1px solid rgba(255,214,160,.45)}
.sec.show{display:block}
.sec p{margin:0 0 10px;font-size:13px;color:rgba(255,230,200,.85)}
input[type=text]{width:100%;font:inherit;font-size:18px;color:#fff;background:rgba(255,240,220,.1);border:1px solid rgba(255,214,160,.5);border-radius:14px;padding:14px;outline:none}
input[type=file]{display:none}
.pick{display:block;width:100%;padding:16px;font-size:16px;font-weight:600;text-align:center;border-radius:16px;background:rgba(255,196,107,.3);border:1px solid #ffc46b;color:#fff;cursor:pointer}
.row{display:flex;gap:10px;margin-top:10px}.row>*{flex:1;padding:12px 6px;font-size:15px}
.msg{font-size:13px;color:#ffd9a3;margin-top:10px;min-height:16px;text-align:center}
</style>
</head>
<body>
<div class="st" id="st"></div>

<div class="pad">
  <button class="u" data-k="up" aria-label="Cima">▲</button>
  <button class="l" data-k="left" aria-label="Esquerda">◀</button>
  <button class="ok" data-k="ok">OK</button>
  <button class="r" data-k="right" aria-label="Direita">▶</button>
  <button class="d" data-k="down" aria-label="Baixo">▼</button>
</div>
<div class="corner">
  <button data-k="back">↩ Voltar</button>
  <button data-k="home">⌂ Início</button>
</div>

<div class="vol">
  <button data-k="voldown" data-repeat="1">VOL −</button>
  <button data-k="volup" data-repeat="1">VOL +</button>
</div>

<button class="power" data-k="power">⏻ LIGA / DESLIGA</button>

<div class="tools">
  <button data-sec="sec-type">⌨️ Digitar</button>
  <button data-sec="sec-apk">📦 Instalar app</button>
  <button data-sec="sec-wall">🖼 Papel de parede</button>
</div>

<div class="sec" id="sec-type">
  <p>Abra um campo de texto na TV e escreva aqui.</p>
  <input type="text" id="txt" placeholder="Escreva e toque em Enviar" autocomplete="off" autocapitalize="off">
  <div class="row">
    <button id="send">Enviar</button><button id="bs">⌫</button><button id="ent">OK ✓</button>
  </div>
  <div class="msg" id="m-type"></div>
</div>

<div class="sec" id="sec-apk">
  <p>Escolha um arquivo .apk no celular. A TV abre a instalação: confirme lá com o controle.</p>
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

<h2>ABRIR APP</h2>
<div class="apps" id="apps"></div>

<script>
var T = location.pathname.split('/')[1];
function api(p){
  return fetch('/' + T + '/api/' + p, {method:'POST', body:''}).then(function(r){ setSt(''); return r.json(); })
    .catch(function(){ setSt('Sem conexão com a TV'); return {ok:false}; });
}
function buzz(){ if (navigator.vibrate) navigator.vibrate(12); }
function setSt(t){ document.getElementById('st').textContent = t; }

document.querySelectorAll('[data-k]').forEach(function(b){
  var k = b.getAttribute('data-k');
  var timer = null;
  function fire(){ buzz(); api('key?k=' + k); }
  if (b.getAttribute('data-repeat')) {
    // segurar o volume repete
    var start = function(e){ e.preventDefault(); fire(); timer = setInterval(fire, 220); };
    var stop = function(){ if (timer) { clearInterval(timer); timer = null; } };
    b.addEventListener('touchstart', start, {passive:false});
    b.addEventListener('touchend', stop); b.addEventListener('touchcancel', stop);
    b.addEventListener('mousedown', start); b.addEventListener('mouseup', stop); b.addEventListener('mouseleave', stop);
  } else {
    b.addEventListener('click', fire);
  }
});

// seções opcionais (abrem e fecham)
document.querySelectorAll('[data-sec]').forEach(function(b){
  b.addEventListener('click', function(){
    var id = b.getAttribute('data-sec');
    document.querySelectorAll('.sec').forEach(function(s){ if (s.id !== id) s.classList.remove('show'); });
    document.querySelectorAll('[data-sec]').forEach(function(o){ if (o !== b) o.classList.remove('on'); });
    document.getElementById(id).classList.toggle('show'); b.classList.toggle('on');
  });
});

// digitar
var txt = document.getElementById('txt');
function typeMsg(r){ document.getElementById('m-type').textContent = (r && r.ok === false && r.msg) ? r.msg : ''; }
document.getElementById('send').onclick = function(){ buzz(); if (!txt.value) return; fetch('/' + T + '/api/text', {method:'POST', body: txt.value}).then(function(r){ return r.json(); }).then(function(r){ typeMsg(r); if (r.ok) txt.value = ''; }); };
txt.addEventListener('keydown', function(e){ if (e.key === 'Enter') { e.preventDefault(); document.getElementById('send').click(); } });
document.getElementById('bs').onclick = function(){ buzz(); api('backspace').then(typeMsg); };
document.getElementById('ent').onclick = function(){ buzz(); api('enter').then(typeMsg); };

// enviar arquivo (APK ou foto) com barra de progresso no texto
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

api('apps').then(function(r){
  var box = document.getElementById('apps');
  (r.apps || []).forEach(function(a){
    var b = document.createElement('button'); b.className = 'app';
    var img = document.createElement('img'); img.src = '/' + T + '/icon/' + a.pkg; img.alt = '';
    var s = document.createElement('span'); s.textContent = a.label;
    b.appendChild(img); b.appendChild(s);
    b.onclick = function(){ buzz(); api('launch?pkg=' + encodeURIComponent(a.pkg)); };
    box.appendChild(b);
  });
});
</script>
</body>
</html>
"""
}
