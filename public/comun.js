/* Utilidades compartidas: acceso a la API (servidor o modo demo), dibujo de camisetas, formato. */
(function () {
  'use strict';

  // ---------- almacenamiento seguro ----------
  var memoria = {};
  var Almacen = {
    get: function (k) { try { return window.localStorage.getItem(k); } catch (e) { return memoria[k] || null; } },
    set: function (k, v) { try { window.localStorage.setItem(k, v); } catch (e) { memoria[k] = v; } },
    del: function (k) { try { window.localStorage.removeItem(k); } catch (e) { delete memoria[k]; } }
  };

  // ---------- API ----------
  var modo = null, store = null, iniciando = null;
  function iniciar() {
    if (iniciando) return iniciando;
    iniciando = fetch('api/salud', { cache: 'no-store' })
      .then(function (r) { return r.json(); })
      .then(function (j) { if (!j || !j.ok) throw new Error('sin servidor'); modo = 'servidor'; return modo; })
      .catch(function () {
        modo = 'demo';
        store = TeeCore.createStore({
          load: function () { try { return JSON.parse(Almacen.get('teestyle_db')); } catch (e) { return null; } },
          save: function (db) { Almacen.set('teestyle_db', JSON.stringify(db)); }
        });
        return modo;
      });
    return iniciando;
  }
  function llamar(metodo, ruta, cuerpo) {
    return iniciar().then(function () {
      var headers = { 'Content-Type': 'application/json' };
      var tk = Almacen.get('teestyle_admin_token');
      if (tk) headers['x-admin-token'] = tk;
      if (modo === 'demo') {
        var r = store.handle(metodo, '/api/' + ruta, cuerpo ? JSON.parse(JSON.stringify(cuerpo)) : {}, headers);
        var copia = JSON.parse(JSON.stringify(r.body));
        if (r.status >= 400) { var e = new Error(copia.error || 'Error'); e.status = r.status; e.body = copia; throw e; }
        return copia;
      }
      return fetch('api/' + ruta, { method: metodo, headers: headers, body: cuerpo ? JSON.stringify(cuerpo) : undefined, cache: 'no-store' })
        .then(function (res) {
          return res.json().then(function (j) {
            if (!res.ok) { var e = new Error(j.error || 'Error'); e.status = res.status; e.body = j; throw e; }
            return j;
          });
        });
    });
  }

  // ---------- formato ----------
  function pesos(n) { return '$' + Math.round(n).toLocaleString('es-CO').replace(/,/g, '.'); }
  function fecha(t) {
    var d = new Date(t);
    return d.toLocaleDateString('es-CO', { day: '2-digit', month: 'short' }) + ' ' + d.toLocaleTimeString('es-CO', { hour: '2-digit', minute: '2-digit' });
  }
  function mmss(seg) { seg = Math.max(0, seg | 0); return Math.floor(seg / 60) + ':' + ('0' + (seg % 60)).slice(-2); }
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; }); }

  var ESTADOS = {
    pendiente_pago: ['Esperando pago', 'gris'], pagado: ['Pagado', 'verde'], arte_pendiente: ['Arte por aprobar', 'ambar'],
    en_produccion: ['En estampado', 'azul'], despachado: ['Despachado', 'morado'], entregado: ['Entregado', 'verde'],
    rechazado: ['Pago rechazado', 'rojo'], cancelado: ['Cancelado', 'rojo']
  };
  function badge(estado) { var e = ESTADOS[estado] || [estado, 'gris']; return '<span class="badge ' + e[1] + '">' + esc(e[0]) + '</span>'; }

  // ---------- camisetas en SVG ----------
  var COLORES = { Blanco: '#f3f2ee', Negro: '#232327', Arena: '#d8c6a3', Gris: '#9b9ea4', Verde: '#4f6f52' };
  function tinta(colorPrenda) { return (colorPrenda === 'Negro' || colorPrenda === 'Verde' || colorPrenda === 'Gris') ? '#f6efe3' : '#1d1b2f'; }
  var ACENTO = '#ff5a3c';

  function dibujo(diseno, t) {
    var a = ACENTO;
    switch (diseno) {
      case 'montana': return '<g transform="translate(150 165)"><path d="M-55 30 L-20 -25 L0 5 L20 -35 L58 30 Z" fill="none" stroke="' + t + '" stroke-width="4" stroke-linejoin="round"/><path d="M20 -35 L30 -18 L12 -18 Z" fill="' + t + '"/><circle cx="-34" cy="-30" r="8" fill="' + a + '"/><text x="0" y="52" text-anchor="middle" font-family="Georgia,serif" font-size="13" letter-spacing="3" fill="' + t + '">ANDES</text></g>';
      case 'cafe': return '<g transform="translate(150 162)"><ellipse cx="0" cy="0" rx="26" ry="36" fill="' + a + '" transform="rotate(-20)"/><path d="M-6 -30 Q8 0 -4 30" stroke="' + t + '" stroke-width="4" fill="none" transform="rotate(-20)"/><text x="0" y="58" text-anchor="middle" font-family="Georgia,serif" font-size="12" letter-spacing="2" fill="' + t + '">DE ORIGEN</text></g>';
      case 'lluvia': return '<g transform="translate(150 160)"><path d="M-40 0 A40 34 0 0 1 40 0 Z" fill="' + a + '"/><path d="M0 0 L0 32 Q0 40 -8 38" stroke="' + t + '" stroke-width="4" fill="none" stroke-linecap="round"/>' +
        [-34, -12, 14, 36].map(function (x, i) { return '<path d="M' + x + ' ' + (-30 - i % 2 * 10) + ' l-3 9" stroke="' + t + '" stroke-width="3" stroke-linecap="round"/>'; }).join('') + '<text x="0" y="60" text-anchor="middle" font-family="Georgia,serif" font-size="12" letter-spacing="3" fill="' + t + '">BOGOTÁ</text></g>';
      case 'colibri': return '<g transform="translate(150 165)"><path d="M-30 10 Q-5 -20 25 -5 L52 -12 L28 2 Q20 25 -10 22 Z" fill="' + a + '"/><path d="M-10 0 Q-38 -40 -6 -42 Q4 -20 -2 0" fill="' + t + '" opacity="0.9"/><circle cx="16" cy="-3" r="2.5" fill="' + t + '"/></g>';
      case 'carnaval': return '<g transform="translate(150 160)"><path d="M-50 -8 Q-25 -30 0 -10 Q25 -30 50 -8 Q40 22 12 14 Q0 4 -12 14 Q-40 22 -50 -8 Z" fill="' + a + '"/><circle cx="-22" cy="-2" r="7" fill="' + t + '"/><circle cx="22" cy="-2" r="7" fill="' + t + '"/>' +
        '<path d="M-44 -18 L-52 -46 M-30 -24 L-30 -54 M30 -24 L30 -54 M44 -18 L52 -46" stroke="' + t + '" stroke-width="3" stroke-linecap="round"/><text x="0" y="48" text-anchor="middle" font-family="Georgia,serif" font-size="11" letter-spacing="2" fill="' + t + '">EDICIÓN LIMITADA</text></g>';
      case 'bici': return '<g transform="translate(150 160)" fill="none" stroke="' + t + '" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><circle cx="-30" cy="12" r="20"/><circle cx="32" cy="12" r="20" stroke="' + a + '"/><path d="M-30 12 L-8 -18 L22 -18 L32 12 M-8 -18 L4 12 L22 -18 M-14 -28 L-2 -28 M22 -18 L18 -30 L28 -30"/><text x="1" y="58" text-anchor="middle" font-family="Georgia,serif" font-size="12" letter-spacing="3" fill="' + t + '" stroke="none">CICLOVÍA</text></g>';
      default: return '';
    }
  }

  function camiseta(o) {
    o = o || {};
    var col = COLORES[o.color] || o.color || COLORES.Blanco;
    var t = tinta(o.color);
    var contenido = '';
    if (o.diseno) contenido = dibujo(o.diseno, t);
    else {
      if (o.imagen) contenido += '<image href="' + esc(o.imagen) + '" x="100" y="' + (o.texto ? 112 : 120) + '" width="100" height="100" preserveAspectRatio="xMidYMid meet"/>';
      if (o.texto) {
        var tam = o.texto.length > 18 ? 13 : (o.texto.length > 11 ? 17 : 22);
        contenido += '<text x="150" y="' + (o.imagen ? 236 : 176) + '" text-anchor="middle" font-family="Arial Black,Arial,sans-serif" font-weight="900" font-size="' + tam + '" fill="' + esc(o.colorTexto || t) + '">' + esc(o.texto) + '</text>';
      }
      if (!o.imagen && !o.texto) contenido = '<rect x="102" y="112" width="96" height="110" rx="6" fill="none" stroke="' + t + '" stroke-dasharray="6 5" opacity=".45"/><text x="150" y="172" text-anchor="middle" font-family="Arial" font-size="11" fill="' + t + '" opacity=".6">Tu diseño aquí</text>';
    }
    return '<svg viewBox="0 0 300 320" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Camiseta ' + esc(o.color || '') + '">' +
      '<path d="M96 22 L128 10 Q150 34 172 10 L204 22 L282 62 L256 120 L224 104 L224 302 Q150 312 76 302 L76 104 L44 120 L18 62 Z" fill="' + col + '" stroke="rgba(0,0,0,.18)" stroke-width="2" stroke-linejoin="round"/>' +
      '<path d="M128 10 Q150 34 172 10 Q150 46 128 10 Z" fill="rgba(0,0,0,.12)"/>' +
      '<path d="M76 104 L76 302" stroke="rgba(0,0,0,.06)" stroke-width="10"/>' + contenido + '</svg>';
  }

  function aviso(texto, tipo) {
    var c = document.getElementById('avisos');
    if (!c) { c = document.createElement('div'); c.id = 'avisos'; document.body.appendChild(c); }
    var d = document.createElement('div');
    d.className = 'aviso ' + (tipo || '');
    d.setAttribute('role', 'status');
    d.textContent = texto;
    c.appendChild(d);
    setTimeout(function () { d.classList.add('sale'); }, 3800);
    setTimeout(function () { d.remove(); }, 4300);
  }

  window.TS = { api: llamar, iniciar: iniciar, modo: function () { return modo; }, pesos: pesos, fecha: fecha, mmss: mmss, esc: esc, badge: badge, camiseta: camiseta, aviso: aviso, almacen: Almacen, COLORES: COLORES, ESTADOS: ESTADOS };
})();
