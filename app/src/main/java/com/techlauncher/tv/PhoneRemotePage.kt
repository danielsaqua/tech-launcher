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
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;color:#fff;background:radial-gradient(circle at 50% 0%,#5a3214 0%,#24140a 55%,#140a04 100%);min-height:100vh;padding:18px 16px 40px}
h1{font-size:22px;margin:4px 0 2px;font-weight:600}
.sub{color:#ffd9a3;font-size:13px;margin-bottom:16px}
.card{background:linear-gradient(160deg,rgba(255,236,210,.14),rgba(60,34,15,.35));border:1px solid rgba(255,214,160,.45);border-radius:22px;padding:16px;margin-bottom:14px}
.card h2{font-size:14px;color:#ffd9a3;margin:0 0 12px;font-weight:600;letter-spacing:.3px}
button{font:inherit;color:#fff;background:rgba(255,240,220,.12);border:1px solid rgba(255,214,160,.4);border-radius:16px;padding:14px 10px;cursor:pointer;transition:transform .08s,background .15s}
button:active{transform:scale(.94);background:rgba(255,196,107,.5)}
.row{display:flex;gap:10px}.row>*{flex:1}
.pad{position:relative;width:250px;height:250px;margin:4px auto 14px;border-radius:50%;background:radial-gradient(circle at 35% 30%,rgba(255,240,215,.2),rgba(90,50,20,.35));border:2px solid rgba(255,214,160,.55);box-shadow:0 0 40px rgba(255,160,60,.25)}
.pad button{position:absolute;width:76px;height:76px;border-radius:50%;font-size:26px;padding:0;background:rgba(255,240,220,.08)}
.pad .u{left:87px;top:6px}.pad .d{left:87px;bottom:6px}.pad .l{left:6px;top:87px}.pad .r{right:6px;top:87px}
.pad .ok{left:75px;top:75px;width:100px;height:100px;background:rgba(255,196,107,.35);border:2px solid #ffc46b;font-size:22px;font-weight:700}
input{width:100%;font:inherit;font-size:18px;color:#fff;background:rgba(255,240,220,.1);border:1px solid rgba(255,214,160,.5);border-radius:14px;padding:14px;outline:none}
input:focus{border-color:#ffc46b}
.hint{font-size:12px;color:rgba(255,230,200,.7);margin-top:8px;min-height:16px}
.apps{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}
.app{display:flex;flex-direction:column;align-items:center;gap:6px;padding:10px 4px;font-size:11px;text-align:center}
.app img{width:44px;height:44px;border-radius:12px}
.app span{display:block;width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.accent{background:rgba(255,196,107,.3);border-color:#ffc46b}
</style>
</head>
<body>
<h1>Controle da TV</h1>
<div class="sub" id="st">Conectado à Mi Box</div>

<div class="card">
  <div class="pad">
    <button class="u" data-k="up">▲</button>
    <button class="l" data-k="left">◀</button>
    <button class="ok" data-k="ok">OK</button>
    <button class="r" data-k="right">▶</button>
    <button class="d" data-k="down">▼</button>
  </div>
  <div class="row">
    <button data-k="back">↩ Voltar</button>
    <button data-k="home">⌂ Início</button>
    <button data-k="playpause">⏯</button>
  </div>
  <div class="row" style="margin-top:10px">
    <button data-k="rewind">⏪</button>
    <button data-k="voldown">🔉</button>
    <button data-k="mute">🔇</button>
    <button data-k="volup">🔊</button>
    <button data-k="forward">⏩</button>
  </div>
</div>

<div class="card">
  <h2>DIGITAR NA TV</h2>
  <input id="txt" placeholder="Escreva aqui e toque em Enviar" autocomplete="off" autocapitalize="off">
  <div class="row" style="margin-top:10px">
    <button id="send" class="accent">Enviar</button>
    <button id="bs">⌫</button>
    <button id="clr">Limpar</button>
    <button id="ent">OK ✓</button>
  </div>
  <div class="hint" id="th"></div>
</div>

<div class="card">
  <h2>ABRIR APP</h2>
  <div class="apps" id="apps"></div>
</div>

<script>
var T = location.pathname.split('/')[1];
function api(p, body){
  return fetch('/' + T + '/api/' + p, {method:'POST', body: body || ''}).then(function(r){ return r.json(); }).catch(function(){ setSt('Sem conexão com a TV', true); return {ok:false}; });
}
function buzz(){ if (navigator.vibrate) navigator.vibrate(12); }
function setSt(t, bad){ var e = document.getElementById('st'); e.textContent = t; e.style.color = bad ? '#ff9e80' : '#ffd9a3'; }
function hint(t){ document.getElementById('th').textContent = t || ''; }
function textRes(r){ if (r && r.ok === false && r.msg) hint(r.msg); else hint(''); }

document.querySelectorAll('[data-k]').forEach(function(b){
  b.addEventListener('click', function(){ buzz(); api('key?k=' + b.getAttribute('data-k')); });
});
var txt = document.getElementById('txt');
document.getElementById('send').onclick = function(){ buzz(); if (!txt.value) return; api('text', txt.value).then(function(r){ textRes(r); if (r.ok) txt.value=''; }); };
txt.addEventListener('keydown', function(e){ if (e.key === 'Enter') { e.preventDefault(); document.getElementById('send').click(); } });
document.getElementById('bs').onclick = function(){ buzz(); api('backspace').then(textRes); };
document.getElementById('clr').onclick = function(){ buzz(); api('clear').then(textRes); };
document.getElementById('ent').onclick = function(){ buzz(); api('enter').then(textRes); };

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
setInterval(function(){
  api('status').then(function(r){
    if (!r || r.ok === false) return;
    setSt(r.typing ? 'Campo de texto aberto na TV: pode digitar' : 'Conectado à Mi Box', false);
  });
}, 3000);
</script>
</body>
</html>
"""
}
