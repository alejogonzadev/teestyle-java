(function () {
  'use strict';
  var $ = function (s) { return document.querySelector(s); };
  var productos = [], precioPers = 55000, filtro = 'todo';
  var carrito = null, finReserva = 0;
  var sel = { producto: null, color: null, sku: null };
  var pers = { color: 'Blanco', talla: 'M', texto: '', colorTexto: '', imagen: null };
  var prendas = [];

  // ---------- carga ----------
  function cargarProductos() {
    return TS.api('GET', 'productos').then(function (r) {
      productos = r.productos; precioPers = r.precioPersonalizada;
      pintarGrilla();
      if (sel.producto) { sel.producto = productos.filter(function (p) { return p.id === sel.producto.id; })[0]; pintarModal(); }
    });
  }
  function cargarPrendas() { return TS.api('GET', 'prenda-lisa').then(function (r) { prendas = r.prendas; pintarPers(); }); }
  function cargarCarrito() {
    var id = TS.almacen.get('teestyle_cart');
    if (!id) { carrito = null; pintarCarrito(); return Promise.resolve(); }
    return TS.api('GET', 'carrito/' + id).then(function (r) {
      carrito = r.carrito; finReserva = Date.now() + carrito.segundosRestantes * 1000;
      if (carrito.estado === 'liberado' || carrito.estado === 'confirmado') {
        if (carrito.estado === 'liberado' && carrito.items.length) TS.aviso('Tu reserva venció y las unidades volvieron al inventario.', 'error');
        TS.almacen.del('teestyle_cart'); carrito = null;
      }
      pintarCarrito();
    }).catch(function () { TS.almacen.del('teestyle_cart'); carrito = null; pintarCarrito(); });
  }

  // ---------- catálogo ----------
  function totalDisp(p) { return p.variantes.reduce(function (s, v) { return s + v.disponible; }, 0); }
  function pintarGrilla() {
    var lista = productos.filter(function (p) { return filtro === 'todo' || p.tipo === filtro; });
    $('#grilla').innerHTML = lista.map(function (p) {
      var d = totalDisp(p), col = p.variantes[0].color;
      var etq = d === 0 ? '<span class="etq ago">Agotada</span>' : (p.tipo === 'limitada' ? '<span class="etq lim">Edición limitada</span>' : '');
      var quedan = d > 0 && d <= 12 ? '<span class="quedan">Quedan ' + d + '</span>' : '<span class="col">' + uniq(p.variantes.map(function (v) { return v.color; })).join(' · ') + '</span>';
      return '<button class="tarjeta" data-id="' + p.id + '"><div class="foto">' + etq + TS.camiseta({ color: col, diseno: p.diseno }) + '</div>' +
        '<div class="info"><div class="col">' + TS.esc(p.coleccion) + '</div><h3>' + TS.esc(p.nombre) + '</h3><div class="fila"><span class="precio">' + TS.pesos(p.precio) + '</span>' + quedan + '</div></div></button>';
    }).join('') || '<p class="vacio">No hay productos en esta categoría.</p>';
  }
  function uniq(a) { return a.filter(function (x, i) { return a.indexOf(x) === i; }); }

  // ---------- modal de producto ----------
  function abrirProducto(id) {
    sel.producto = productos.filter(function (p) { return p.id === id; })[0];
    sel.color = sel.producto.variantes[0].color; sel.sku = null;
    var primera = sel.producto.variantes.filter(function (v) { return v.color === sel.color && v.disponible > 0; })[0];
    if (primera) sel.sku = primera.sku;
    pintarModal();
    $('#veloProducto').classList.remove('oculto');
    $('#mAgregar').focus();
  }
  function pintarModal() {
    var p = sel.producto; if (!p) return;
    $('#mFoto').innerHTML = TS.camiseta({ color: sel.color, diseno: p.diseno });
    $('#mColeccion').textContent = p.coleccion; $('#mNombre').textContent = p.nombre; $('#mPrecio').textContent = TS.pesos(p.precio); $('#mDesc').textContent = p.descripcion;
    $('#mColores').innerHTML = uniq(p.variantes.map(function (v) { return v.color; })).map(function (c) {
      return '<button class="muestra" style="background:' + TS.COLORES[c] + '" data-color="' + c + '" aria-pressed="' + (c === sel.color) + '" title="' + c + '" aria-label="Color ' + c + '"></button>';
    }).join('');
    var vs = p.variantes.filter(function (v) { return v.color === sel.color; });
    $('#mTallas').innerHTML = vs.map(function (v) {
      return '<button class="talla" data-sku="' + v.sku + '" aria-pressed="' + (v.sku === sel.sku) + '"' + (v.disponible ? '' : ' disabled') + '>' + v.talla + '<small>' + (v.disponible ? (v.disponible <= 3 ? 'quedan ' + v.disponible : 'disponible') : 'agotada') + '</small></button>';
    }).join('');
    var v = vs.filter(function (x) { return x.sku === sel.sku; })[0];
    $('#mDisp').textContent = v ? 'Disponibles en ' + v.talla + ': ' + v.disponible + ' (incluye lo que no está reservado en otros carritos).' : 'Elige una talla.';
    $('#mAgregar').disabled = !v || v.disponible === 0;
    $('#mAgregar').textContent = vs.every(function (x) { return !x.disponible; }) ? 'Agotada en este color' : 'Agregar al carrito';
  }
  function agregarProducto() {
    if (!sel.sku) return TS.aviso('Elige una talla.', 'error');
    var btn = $('#mAgregar'); btn.disabled = true;
    TS.api('POST', 'carrito', { cartId: TS.almacen.get('teestyle_cart'), sku: sel.sku, qty: parseInt($('#mCant').value, 10) })
      .then(function (r) { guardarCarrito(r); $('#veloProducto').classList.add('oculto'); TS.aviso('Agregado. Tu talla queda reservada 15 minutos.', 'ok'); abrirCajon(); })
      .catch(function (e) { TS.aviso(e.message, 'error'); })
      .then(function () { btn.disabled = false; cargarProductos(); });
  }
  function guardarCarrito(r) { TS.almacen.set('teestyle_cart', r.cartId); carrito = r.carrito; finReserva = Date.now() + carrito.segundosRestantes * 1000; pintarCarrito(); }

  // ---------- personalizador ----------
  function pintarPers() {
    $('#lienzoPers').innerHTML = TS.camiseta({ color: pers.color, texto: pers.texto, colorTexto: pers.colorTexto, imagen: pers.imagen });
    var colores = uniq(prendas.map(function (p) { return p.color; }));
    $('#persColores').innerHTML = colores.map(function (c) { return '<button type="button" class="muestra" style="background:' + TS.COLORES[c] + '" data-pcolor="' + c + '" aria-pressed="' + (c === pers.color) + '" aria-label="Color ' + c + '" title="' + c + '"></button>'; }).join('');
    var ps = prendas.filter(function (p) { return p.color === pers.color; });
    $('#persTallas').innerHTML = ps.map(function (p) { return '<button type="button" class="talla" data-ptalla="' + p.talla + '" aria-pressed="' + (p.talla === pers.talla) + '"' + (p.disponible ? '' : ' disabled') + '>' + p.talla + '<small>' + (p.disponible ? (p.disponible <= 3 ? 'quedan ' + p.disponible : 'disponible') : 'agotada') + '</small></button>'; }).join('');
    var actual = ps.filter(function (p) { return p.talla === pers.talla; })[0];
    $('#persDisp').textContent = actual ? 'Camisetas lisas disponibles para personalizar: ' + actual.disponible : '';
    $('#persPrecio').textContent = TS.pesos(precioPers);
    $('#persAgregar').disabled = !actual || !actual.disponible;
  }
  function leerImagen(file) {
    if (!file) return;
    if (!/^image\/(png|jpeg)$/.test(file.type)) return TS.aviso('Solo se aceptan imágenes PNG o JPG.', 'error');
    if (file.size > 500 * 1024) { $('#persImagen').value = ''; return TS.aviso('La imagen pesa más de 500 KB. Usa una más liviana.', 'error'); }
    var fr = new FileReader();
    fr.onload = function () { pers.imagen = fr.result; pintarPers(); };
    fr.readAsDataURL(file);
  }
  function agregarPers(ev) {
    ev.preventDefault();
    if (!pers.texto.trim() && !pers.imagen) return TS.aviso('Escribe un texto o sube una imagen.', 'error');
    $('#persAgregar').disabled = true;
    TS.api('POST', 'carrito', { cartId: TS.almacen.get('teestyle_cart'), personalizada: true, qty: 1, arte: { talla: pers.talla, color: pers.color, texto: pers.texto.trim(), colorTexto: pers.colorTexto, imagen: pers.imagen } })
      .then(function (r) { guardarCarrito(r); TS.aviso('Camiseta personalizada agregada.', 'ok'); abrirCajon(); })
      .catch(function (e) { TS.aviso(e.message, 'error'); })
      .then(function () { cargarPrendas(); });
  }

  // ---------- carrito ----------
  function abrirCajon() { $('#cajon').classList.add('abierto'); }
  function cerrarCajon() { $('#cajon').classList.remove('abierto'); }
  function miniatura(l) {
    return l.tipo === 'personalizada' ? TS.camiseta({ color: l.color, texto: l.arte.texto, colorTexto: l.arte.colorTexto, imagen: l.arte.imagen }) : TS.camiseta({ color: l.color, diseno: l.diseno });
  }
  function pintarCarrito() {
    var n = carrito ? carrito.items.reduce(function (s, l) { return s + l.qty; }, 0) : 0;
    $('#cuenta').textContent = n;
    if (!carrito || !carrito.items.length) {
      $('#cajonContenido').innerHTML = '<div class="vacio">Tu carrito está vacío.<br><br><a class="btn claro peq" href="#catalogo" id="irCatalogo">Ver catálogo</a></div>';
      $('#cajonPie').innerHTML = ''; return;
    }
    if (carrito.estado === 'en_pago') {
      $('#cajonContenido').innerHTML = '<div class="reserva">Tienes el pedido <b>' + TS.esc(carrito.pedidoRef) + '</b> esperando pago. Tus unidades siguen reservadas.</div>';
      $('#cajonPie').innerHTML = '<a class="btn coral" style="width:100%;justify-content:center" data-pagar="' + TS.esc(carrito.pedidoRef) + '" href="pago.html?ref=' + encodeURIComponent(carrito.pedidoRef) + '">Continuar con el pago</a>';
      return;
    }
    $('#cajonContenido').innerHTML = '<div class="reserva">⏱ Unidades reservadas para ti por <b id="relojCajon">' + TS.mmss((finReserva - Date.now()) / 1000) + '</b></div>' +
      carrito.items.map(function (l) {
        return '<div class="linea"><div class="mini">' + miniatura(l) + '</div><div><div class="nom">' + TS.esc(l.nombre) + '</div><div class="det">' + TS.esc(l.color) + ' · Talla ' + TS.esc(l.talla) + ' · Cant. ' + l.qty +
          (l.tipo === 'personalizada' ? '<br>Arte: ' + TS.esc(l.arte.texto || 'imagen') + (l.arte.imagen ? ' + imagen' : '') : '') + '</div><button class="quitar" data-quitar="' + l.lineId + '">Quitar</button></div><div class="precio" style="font-size:15px">' + TS.pesos(l.qty * l.precio) + '</div></div>';
      }).join('');
    var g = function (k) { var v = TS.almacen.get('teestyle_cliente_' + k); return v ? TS.esc(v) : ''; };
    $('#cajonPie').innerHTML = '<div class="totales"><span>Total</span><span>' + TS.pesos(carrito.total) + '</span></div>' +
      '<form id="formCheckout" novalidate>' +
      '<div class="campo"><label for="cNombre">Nombre completo</label><input type="text" id="cNombre" autocomplete="name" value="' + g('nombre') + '"></div>' +
      '<div class="dos"><div class="campo"><label for="cEmail">Correo</label><input type="email" id="cEmail" autocomplete="email" value="' + g('email') + '"></div>' +
      '<div class="campo"><label for="cTel">Celular</label><input type="tel" id="cTel" autocomplete="tel" value="' + g('telefono') + '"></div></div>' +
      '<div class="dos"><div class="campo"><label for="cDir">Dirección</label><input type="text" id="cDir" autocomplete="street-address" value="' + g('direccion') + '"></div>' +
      '<div class="campo"><label for="cCiudad">Ciudad</label><input type="text" id="cCiudad" autocomplete="address-level2" value="' + g('ciudad') + '"></div></div>' +
      '<button class="btn coral" style="width:100%;justify-content:center" id="btnPagar">Ir a pagar ' + TS.pesos(carrito.total) + '</button></form>';
  }
  function quitar(lineId) {
    TS.api('DELETE', 'carrito/' + carrito.id + '/' + lineId).then(function (r) { carrito = r.carrito; pintarCarrito(); cargarProductos(); cargarPrendas(); }).catch(function (e) { TS.aviso(e.message, 'error'); cargarCarrito(); });
  }
  function irAPagar(ev) {
    ev.preventDefault();
    var cliente = { nombre: $('#cNombre').value, email: $('#cEmail').value, telefono: $('#cTel').value, direccion: $('#cDir').value, ciudad: $('#cCiudad').value };
    Object.keys(cliente).forEach(function (k) { TS.almacen.set('teestyle_cliente_' + k, cliente[k]); });
    $('#btnPagar').disabled = true;
    TS.api('POST', 'checkout', { cartId: carrito.id, cliente: cliente })
      .then(function (r) { TS.almacen.set('teestyle_pago_ref', r.pedido.ref); location.href = 'pago.html?ref=' + encodeURIComponent(r.pedido.ref); })
      .catch(function (e) { TS.aviso(e.message, 'error'); $('#btnPagar').disabled = false; if (e.status === 410) cargarCarrito(); });
  }
  function tic() {
    if (!carrito || carrito.estado !== 'activo' || !carrito.items.length) { $('#relojBarra').textContent = ''; return; }
    var s = (finReserva - Date.now()) / 1000;
    $('#relojBarra').textContent = TS.mmss(s);
    var r = $('#relojCajon'); if (r) r.textContent = TS.mmss(s);
    if (s <= 0) { cargarCarrito().then(cargarProductos); }
  }

  // ---------- consulta de pedido ----------
  function verPedido(ref) {
    TS.api('GET', 'pedidos/' + encodeURIComponent(ref)).then(function (r) {
      var p = r.pedido;
      $('#pedidoCuerpo').innerHTML = '<div class="col">Pedido</div><h3>' + TS.esc(p.ref) + '</h3><p>' + TS.badge(p.estado) + ' &nbsp; <b>' + TS.pesos(p.total) + '</b></p>' +
        '<p style="color:var(--tinta2);font-size:14px">' + p.items.map(function (l) { return l.qty + ' × ' + TS.esc(l.nombre) + ' (' + TS.esc(l.color) + ', ' + TS.esc(l.talla) + ')'; }).join('<br>') + '</p>' +
        (p.guia ? '<p>Guía de envío: <b>' + TS.esc(p.guia) + '</b></p>' : '') +
        '<ul class="linea-tiempo">' + p.historial.slice().reverse().map(function (h) { return '<li><time>' + TS.fecha(h.fecha) + '</time>' + TS.esc(h.texto) + '</li>'; }).join('') + '</ul>';
      $('#veloPedido').classList.remove('oculto');
    }).catch(function () { TS.aviso('No encontramos un pedido con la referencia ' + ref + '.', 'error'); });
  }

  // ---------- eventos ----------
  document.addEventListener('click', function (e) {
    var t = e.target.closest('button, a'); if (!t) {
      if (e.target.classList.contains('velo')) e.target.classList.add('oculto');
      return;
    }
    if (t.dataset.id) return abrirProducto(t.dataset.id);
    if (t.dataset.filtro) { filtro = t.dataset.filtro; document.querySelectorAll('[data-filtro]').forEach(function (b) { b.setAttribute('aria-pressed', b === t); }); return pintarGrilla(); }
    if (t.dataset.filtroRapido) { filtro = t.dataset.filtroRapido; document.querySelectorAll('[data-filtro]').forEach(function (b) { b.setAttribute('aria-pressed', b.dataset.filtro === filtro); }); return pintarGrilla(); }
    if (t.dataset.color) { sel.color = t.dataset.color; var v = sel.producto.variantes.filter(function (x) { return x.color === sel.color && x.disponible > 0; })[0]; sel.sku = v ? v.sku : null; return pintarModal(); }
    if (t.dataset.sku) { sel.sku = t.dataset.sku; return pintarModal(); }
    if (t.dataset.pcolor) { pers.color = t.dataset.pcolor; return pintarPers(); }
    if (t.dataset.ptalla) { pers.talla = t.dataset.ptalla; return pintarPers(); }
    if (t.dataset.pagar) TS.almacen.set('teestyle_pago_ref', t.dataset.pagar);
    if (t.dataset.quitar) return quitar(t.dataset.quitar);
    if (t.hasAttribute('data-cerrar')) return t.closest('.velo').classList.add('oculto');
    if (t.id === 'mAgregar') return agregarProducto();
    if (t.id === 'btnCarrito') return abrirCajon();
    if (t.id === 'cerrarCajon' || t.id === 'irCatalogo') return cerrarCajon();
    if (t.id === 'persQuitarImg') { pers.imagen = null; $('#persImagen').value = ''; return pintarPers(); }
    if (t.id === 'lnkPedido') { e.preventDefault(); var ref = TS.almacen.get('teestyle_ultimo_pedido'); if (ref) verPedido(ref); else $('#refConsulta').focus(); }
  });
  document.addEventListener('submit', function (e) {
    if (e.target.id === 'formCheckout') return irAPagar(e);
    if (e.target.id === 'formPers') return agregarPers(e);
    if (e.target.id === 'formConsulta') { e.preventDefault(); var ref = $('#refConsulta').value.trim().toUpperCase(); if (ref) verPedido(ref); }
  });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') { document.querySelectorAll('.velo').forEach(function (v) { v.classList.add('oculto'); }); cerrarCajon(); } });
  $('#persTexto').addEventListener('input', function (e) { pers.texto = e.target.value; pintarPers(); });
  $('#persColorTexto').addEventListener('change', function (e) { pers.colorTexto = e.target.value; pintarPers(); });
  $('#persImagen').addEventListener('change', function (e) { leerImagen(e.target.files[0]); });

  // ---------- inicio ----------
  $('#heroA').innerHTML = TS.camiseta({ color: 'Negro', diseno: 'carnaval' });
  $('#heroB').innerHTML = TS.camiseta({ color: 'Blanco', diseno: 'montana' });
  TS.iniciar().then(function (modo) {
    if (modo === 'demo') $('#franjaDemo').classList.remove('oculto');
    return Promise.all([cargarProductos(), cargarPrendas(), cargarCarrito()]);
  }).then(function () {
    var m = location.hash.match(/pedido=([A-Z0-9-]+)/i); if (m) verPedido(m[1]);
    else if (location.hash === '#mipedido' && TS.almacen.get('teestyle_ultimo_pedido')) verPedido(TS.almacen.get('teestyle_ultimo_pedido'));
  });
  setInterval(tic, 1000);
  setInterval(function () { cargarProductos(); cargarPrendas(); }, 8000); // existencias casi en tiempo real
})();
