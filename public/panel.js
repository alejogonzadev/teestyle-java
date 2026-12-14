(function () {
  'use strict';
  var $ = function (s) { return document.querySelector(s); };
  var vista = 'resumen', pedidoSel = null, filtroEstado = 'todos', grupoInv = 'terminado', ultima = 0;
  var TITULOS = { resumen: 'Resumen', pedidos: 'Pedidos', inventario: 'Inventario', whatsapp: 'Venta por WhatsApp', reportes: 'Reportes', conciliacion: 'Conciliación de pagos' };

  function salir() { TS.almacen.del('teestyle_admin_token'); $('#vistaApp').classList.add('oculto'); $('#vistaLogin').classList.remove('oculto'); }
  function manejarError(e) { if (e.status === 401) { salir(); TS.aviso('Tu sesión venció. Ingresa de nuevo.', 'error'); } else TS.aviso(e.message, 'error'); }

  // ---------- vistas ----------
  function render(silencioso) {
    if (silencioso && editando()) return Promise.resolve();
    var p;
    if (vista === 'resumen') p = TS.api('GET', 'admin/resumen').then(vResumen);
    else if (vista === 'pedidos') p = TS.api('GET', 'admin/pedidos').then(vPedidos);
    else if (vista === 'inventario') p = TS.api('GET', 'admin/inventario').then(vInventario);
    else if (vista === 'whatsapp') p = silencioso ? Promise.resolve() : TS.api('GET', 'productos').then(vWhatsapp);
    else if (vista === 'reportes') p = TS.api('GET', 'admin/reportes').then(vReportes);
    else p = TS.api('GET', 'admin/conciliacion').then(vConciliacion);
    return p.then(function () { ultima = Date.now(); return TS.api('GET', 'admin/resumen'); })
      .then(function (r) { var n = $('#numArte'); n.textContent = r.artesPendientes; n.classList.toggle('oculto', !r.artesPendientes); })
      .catch(manejarError);
  }
  function editando() {
    var a = document.activeElement;
    if (a && $('#vista').contains(a) && /INPUT|SELECT|TEXTAREA/.test(a.tagName)) return true;
    return Array.prototype.some.call(document.querySelectorAll('.stock-in'), function (i) { return i.value !== i.dataset.orig; });
  }

  function vResumen(r) {
    $('#vista').innerHTML =
      '<div class="kpis">' +
      kpi(TS.pesos(r.ventasHoy), 'Ventas de hoy (' + r.pedidosHoy + ' pedidos)') +
      kpi(TS.pesos(r.ventas7d), 'Ventas últimos 7 días') +
      kpi(r.porDespachar, 'Pedidos por despachar') +
      kpi(r.artesPendientes, 'Artes por aprobar', r.artesPendientes > 0) +
      kpi(r.unidadesReservadas, 'Unidades reservadas en ' + r.reservasActivas + ' carritos') +
      kpi(r.stockBajo.length, 'Referencias con 3 o menos unidades', r.stockBajo.length > 0) +
      '</div><div class="cols"><div class="caja"><h3>Stock bajo</h3>' +
      (r.stockBajo.length ? '<table class="t"><tr><th>Producto</th><th>Talla</th><th>Color</th><th class="num">Disponible</th></tr>' +
        r.stockBajo.slice(0, 10).map(function (f) { return '<tr><td>' + TS.esc(f.producto) + '</td><td>' + f.talla + '</td><td>' + f.color + '</td><td class="num bajo">' + f.disponible + '</td></tr>'; }).join('') + '</table>' +
        (r.stockBajo.length > 10 ? '<p class="ayuda">y ' + (r.stockBajo.length - 10) + ' más en Inventario.</p>' : '') : '<p class="ayuda">Todo el inventario está por encima del mínimo.</p>') +
      '</div><div class="caja"><h3>Últimos movimientos de inventario</h3>' +
      (r.movimientos.length ? '<table class="t"><tr><th>Fecha</th><th>SKU</th><th>Motivo</th><th class="num">Cant.</th></tr>' +
        r.movimientos.map(function (m) { return '<tr><td>' + TS.fecha(m.fecha) + '</td><td>' + m.sku + '</td><td>' + TS.esc(m.motivo) + ' ' + TS.esc(m.ref) + '</td><td class="num">' + (m.cantidad > 0 ? '+' : '') + m.cantidad + '</td></tr>'; }).join('') + '</table>'
        : '<p class="ayuda">Aún no hay movimientos. Haz una compra en la tienda para verlos aquí.</p>') + '</div></div>';
  }
  function kpi(v, e, alerta) { return '<div class="kpi' + (alerta ? ' alerta' : '') + '"><div class="v">' + v + '</div><div class="e">' + e + '</div></div>'; }

  function vPedidos(r) {
    var lista = r.pedidos.filter(function (p) { return filtroEstado === 'todos' || p.estado === filtroEstado; });
    var sel = r.pedidos.filter(function (p) { return p.ref === pedidoSel; })[0];
    var opciones = ['todos'].concat(Object.keys(TS.ESTADOS)).map(function (k) { return '<option value="' + k + '"' + (k === filtroEstado ? ' selected' : '') + '>' + (k === 'todos' ? 'Todos los estados' : TS.ESTADOS[k][0]) + '</option>'; }).join('');
    $('#vista').innerHTML = '<div class="cols" style="grid-template-columns:1.4fr 1fr"><div class="caja"><div class="herr"><select id="filtroEstado" aria-label="Filtrar por estado">' + opciones + '</select><span class="ayuda">' + lista.length + ' pedidos</span></div>' +
      '<table class="t"><tr><th>Ref.</th><th>Fecha</th><th>Cliente</th><th>Canal</th><th class="num">Total</th><th>Estado</th></tr>' +
      lista.map(function (p) {
        return '<tr class="clic' + (p.ref === pedidoSel ? ' sel' : '') + '" data-ref="' + p.ref + '"><td><b>' + p.ref + '</b></td><td>' + TS.fecha(p.fecha) + '</td><td>' + TS.esc(p.cliente.nombre) + '</td><td>' + (p.canal === 'web' ? 'Web' : 'WhatsApp') + '</td><td class="num">' + TS.pesos(p.total) + '</td><td>' + TS.badge(p.estado) + '</td></tr>';
      }).join('') + '</table></div><div class="caja detalle" id="detalle">' + (sel ? detalle(sel) : '<p class="ayuda">Selecciona un pedido para ver el detalle y las acciones.</p>') + '</div></div>';
  }
  function detalle(p) {
    var acciones = '';
    if (p.estado === 'arte_pendiente') acciones = '<div class="campo"><label for="notaArte">Si hay que corregir, ¿qué le dices al cliente?</label><input type="text" id="notaArte" placeholder="Ej.: la imagen se ve pixelada, envíala en mayor resolución"></div>' +
      '<div class="herr"><button class="btn coral peq" data-arte="si">Aprobar arte y enviar a estampado</button><button class="btn claro peq" data-arte="no">Pedir cambios</button></div>';
    if (p.estado === 'pagado' || p.estado === 'en_produccion') acciones = '<div class="campo"><label for="guia">Número de guía de la transportadora</label><input type="text" id="guia" placeholder="Ej.: 7001234567"></div><div class="herr">' +
      (p.estado === 'pagado' ? '<button class="btn claro peq" data-estado="en_produccion">Marcar en estampado</button>' : '') + '<button class="btn coral peq" data-estado="despachado">Marcar despachado</button></div>';
    if (p.estado === 'despachado') acciones = '<div class="herr"><button class="btn peq" data-estado="entregado">Marcar entregado</button></div>';
    return '<h3>' + p.ref + ' ' + TS.badge(p.estado) + '</h3>' +
      '<p style="margin:0 0 8px;font-size:14px"><b>' + TS.esc(p.cliente.nombre) + '</b><br>' + [p.cliente.email, p.cliente.telefono, [p.cliente.direccion, p.cliente.ciudad].filter(Boolean).join(', ')].filter(Boolean).map(TS.esc).join('<br>') + '</p>' +
      '<table class="t">' + p.items.map(function (l) {
        return '<tr><td>' + (l.tipo === 'personalizada' ? '<div class="arte-prev">' + TS.camiseta({ color: l.color, texto: l.arte.texto, colorTexto: l.arte.colorTexto, imagen: l.arte.imagen }) + '</div>' : '') +
          l.qty + ' × ' + TS.esc(l.nombre) + '<br><span class="ayuda">' + TS.esc(l.color) + ' · ' + TS.esc(l.talla) + ' · ' + TS.esc(l.tipo === 'personalizada' ? l.skuLisa : l.sku) + '</span></td><td class="num">' + TS.pesos(l.qty * l.precio) + '</td></tr>';
      }).join('') + '<tr><td><b>Total</b></td><td class="num"><b>' + TS.pesos(p.total) + '</b></td></tr></table>' +
      '<p class="ayuda">Pago: ' + TS.esc(p.pago.metodo || '—') + ' · ' + TS.esc(p.pago.estado) + (p.pago.transaccionId ? ' · ' + TS.esc(p.pago.transaccionId) : '') + (p.guia ? '<br>Guía: ' + TS.esc(p.guia) : '') +
      (p.arte && p.arte.nota ? '<br>Cambios pedidos: ' + TS.esc(p.arte.nota) : '') + '</p>' + acciones +
      '<h3 style="margin-top:16px">Historial</h3><ul class="linea-tiempo">' + p.historial.slice().reverse().map(function (h) { return '<li><time>' + TS.fecha(h.fecha) + '</time>' + TS.esc(h.texto) + '</li>'; }).join('') + '</ul>';
  }

  function vInventario(r) {
    var filas = r.inventario.filter(function (f) { return f.grupo === grupoInv; });
    $('#vista').innerHTML = '<div class="caja"><div class="herr">' +
      '<button class="chip" data-grupo="terminado" aria-pressed="' + (grupoInv === 'terminado') + '">Producto terminado</button>' +
      '<button class="chip" data-grupo="lisa" aria-pressed="' + (grupoInv === 'lisa') + '">Camisetas lisas (para personalizar)</button>' +
      '<span class="ayuda">«Reservado» son unidades en carritos que aún no han pagado; se liberan solas a los 15 minutos.</span></div>' +
      '<table class="t"><tr><th>Producto</th><th>SKU</th><th>Talla</th><th>Color</th><th class="num">Reservado</th><th class="num">Disponible</th><th class="num">Stock físico</th><th></th></tr>' +
      filas.map(function (f) {
        return '<tr><td>' + TS.esc(f.producto) + '</td><td>' + f.sku + '</td><td>' + f.talla + '</td><td>' + f.color + '</td><td class="num">' + f.reservado + '</td><td class="num' + (f.bajo ? ' bajo' : '') + '">' + f.disponible + '</td>' +
          '<td class="num"><input class="stock-in" type="number" min="0" max="999" value="' + f.stock + '" data-orig="' + f.stock + '" data-sku="' + f.sku + '" aria-label="Stock físico de ' + f.sku + '"></td><td><button class="btn peq claro" data-guardar="' + f.sku + '">Guardar</button></td></tr>';
      }).join('') + '</table></div>' +
      '<div class="caja"><h3>Movimientos recientes</h3><table class="t"><tr><th>Fecha</th><th>SKU</th><th>Motivo</th><th class="num">Cant.</th></tr>' +
      (r.movimientos.map(function (m) { return '<tr><td>' + TS.fecha(m.fecha) + '</td><td>' + m.sku + '</td><td>' + TS.esc(m.motivo) + ' ' + TS.esc(m.ref) + '</td><td class="num">' + (m.cantidad > 0 ? '+' : '') + m.cantidad + '</td></tr>'; }).join('') || '<tr><td colspan="4" class="ayuda">Sin movimientos todavía.</td></tr>') + '</table></div>';
  }

  function vWhatsapp(r) {
    var ops = [];
    r.productos.forEach(function (p) { p.variantes.forEach(function (v) { ops.push('<option value="' + v.sku + '"' + (v.disponible ? '' : ' disabled') + '>' + TS.esc(p.nombre) + ' · ' + v.color + ' · ' + v.talla + ' — disp. ' + v.disponible + ' — ' + TS.pesos(p.precio) + '</option>'); }); });
    $('#vista').innerHTML = '<div class="cols"><div class="caja"><h3>Registrar una venta que llegó por chat</h3><p class="ayuda" style="margin-top:-6px">Así las ventas de WhatsApp también descuentan inventario y aparecen en los reportes.</p>' +
      '<form id="formWa" novalidate><div class="campo"><label for="waSku">Producto, color y talla</label><select id="waSku">' + ops.join('') + '</select></div>' +
      '<div class="dos"><div class="campo"><label for="waCant">Cantidad</label><input type="text" inputmode="numeric" id="waCant" value="1"></div><div class="campo"><label for="waMetodo">Medio de pago</label><select id="waMetodo"><option value="TRANSFERENCIA">Transferencia</option><option value="NEQUI">Nequi</option><option value="EFECTIVO">Efectivo contra entrega</option></select></div></div>' +
      '<div class="dos"><div class="campo"><label for="waCliente">Nombre del cliente</label><input type="text" id="waCliente"></div><div class="campo"><label for="waTel">Celular</label><input type="tel" id="waTel"></div></div>' +
      '<button class="btn coral">Registrar venta</button></form></div>' +
      '<div class="caja"><h3>¿Por qué registrarla aquí?</h3><p style="font-size:14px;color:var(--tinta2)">Antes, las ventas por chat se anotaban en el Excel al final del día y mientras tanto la tienda podía vender la misma unidad. Al registrarla aquí, el descuento es inmediato y la tienda web deja de ofrecer esa unidad.</p></div></div>';
  }

  function vReportes(r) {
    var max = Math.max.apply(null, r.porProducto.map(function (x) { return x.valor; }).concat([1]));
    var canal = r.porCanal, totC = (canal.web || 0) + (canal.whatsapp || 0) || 1;
    $('#vista').innerHTML = '<div class="kpis">' + kpi(TS.pesos(r.totalVentas), 'Ventas aprobadas acumuladas') + kpi(r.pedidos, 'Pedidos pagados') + kpi(TS.pesos(r.pedidos ? r.totalVentas / r.pedidos : 0), 'Valor promedio por pedido') + '</div>' +
      '<div class="cols"><div class="caja"><h3>Ventas por producto</h3><table class="t"><tr><th>Producto</th><th class="num">Unid.</th><th class="num">Valor</th><th style="width:35%"></th></tr>' +
      r.porProducto.map(function (x) { return '<tr><td>' + TS.esc(x.producto) + '</td><td class="num">' + x.unidades + '</td><td class="num">' + TS.pesos(x.valor) + '</td><td><div class="barra-h" style="width:' + Math.max(3, x.valor / max * 100) + '%"></div></td></tr>'; }).join('') + '</table></div>' +
      '<div class="caja"><h3>Ventas por canal</h3><table class="t">' +
      [['Tienda web', canal.web || 0], ['WhatsApp', canal.whatsapp || 0]].map(function (c) { return '<tr><td>' + c[0] + '</td><td class="num">' + TS.pesos(c[1]) + '</td><td class="num">' + Math.round(c[1] / totC * 100) + ' %</td></tr>'; }).join('') + '</table>' +
      '<h3 style="margin-top:20px">Ventas por medio de pago</h3><table class="t">' + Object.keys(r.porMetodo).map(function (k) { return '<tr><td>' + k + '</td><td class="num">' + TS.pesos(r.porMetodo[k]) + '</td></tr>'; }).join('') + '</table></div></div>';
  }

  function vConciliacion(r) {
    var malos = r.filas.filter(function (f) { return !f.cuadra; }).length;
    $('#vista').innerHTML = '<div class="caja"><p class="ayuda" style="margin-top:0">Compara el estado de cada pago reportado por la pasarela con el estado del pedido. ' + (malos ? '<b class="no-c">' + malos + ' pedido(s) no cuadran y requieren revisión.</b>' : '<b class="ok-c">Todos los pagos cuadran con sus pedidos.</b>') + '</p>' +
      '<table class="t"><tr><th>Ref.</th><th>Fecha</th><th>Medio</th><th>Transacción</th><th>Estado pago</th><th>Estado pedido</th><th class="num">Total</th><th>Cuadra</th></tr>' +
      r.filas.map(function (f) { return '<tr><td><b>' + f.ref + '</b></td><td>' + TS.fecha(f.fecha) + '</td><td>' + TS.esc(f.metodo || '—') + '</td><td>' + TS.esc(f.transaccion || '—') + '</td><td>' + f.estadoPago + '</td><td>' + TS.badge(f.estadoPedido) + '</td><td class="num">' + TS.pesos(f.total) + '</td><td>' + (f.cuadra ? '<span class="ok-c">✓</span>' : '<span class="no-c">✕</span>') + '</td></tr>'; }).join('') + '</table></div>';
  }

  // ---------- acciones ----------
  document.addEventListener('click', function (e) {
    var t = e.target.closest('button, tr.clic'); if (!t) return;
    if (t.dataset.vista) {
      vista = t.dataset.vista; $('#tituloVista').textContent = TITULOS[vista];
      document.querySelectorAll('[data-vista]').forEach(function (b) { if (b === t) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current'); });
      return render();
    }
    if (t.dataset.ref) { pedidoSel = t.dataset.ref; return render(); }
    if (t.dataset.grupo) { grupoInv = t.dataset.grupo; return render(); }
    if (t.dataset.arte) {
      return TS.api('POST', 'admin/pedidos/' + pedidoSel + '/arte', { aprobar: t.dataset.arte === 'si', nota: ($('#notaArte') || {}).value })
        .then(function () { TS.aviso(t.dataset.arte === 'si' ? 'Arte aprobado. El pedido pasó a estampado.' : 'Se registró la solicitud de cambios.', 'ok'); render(); }).catch(manejarError);
    }
    if (t.dataset.estado) {
      return TS.api('POST', 'admin/pedidos/' + pedidoSel + '/estado', { estado: t.dataset.estado, guia: ($('#guia') || {}).value })
        .then(function () { TS.aviso('Pedido actualizado.', 'ok'); render(); }).catch(manejarError);
    }
    if (t.dataset.guardar) {
      var inp = document.querySelector('.stock-in[data-sku="' + t.dataset.guardar + '"]');
      return TS.api('POST', 'admin/inventario/ajuste', { sku: t.dataset.guardar, stock: inp.value, motivo: 'Ajuste por conteo físico' })
        .then(function (r) { inp.dataset.orig = String(r.stock); TS.aviso('Stock de ' + r.sku + ' actualizado a ' + r.stock + '.', 'ok'); render(); }).catch(manejarError);
    }
    if (t.id === 'btnSalir') return salir();
    if (t.id === 'btnReiniciar') {
      if (!t.dataset.seguro) { t.dataset.seguro = '1'; t.textContent = '¿Seguro? Clic otra vez para borrar los datos'; setTimeout(function () { delete t.dataset.seguro; t.textContent = 'Reiniciar datos de demostración'; }, 4000); return; }
      delete t.dataset.seguro; t.textContent = 'Reiniciar datos de demostración';
      return TS.api('POST', 'admin/reiniciar').then(function () { TS.almacen.del('teestyle_cart'); pedidoSel = null; TS.aviso('Datos reiniciados.', 'ok'); render(); }).catch(manejarError);
    }
  });
  document.addEventListener('change', function (e) { if (e.target.id === 'filtroEstado') { filtroEstado = e.target.value; e.target.blur(); render(); } });
  document.addEventListener('submit', function (e) {
    e.preventDefault();
    if (e.target.id === 'formLogin') {
      TS.api('POST', 'admin/login', { usuario: $('#lUsuario').value.trim(), clave: $('#lClave').value })
        .then(function (r) { TS.almacen.set('teestyle_admin_token', r.token); entrar(); })
        .catch(function (err) { TS.aviso(err.message, 'error'); });
    }
    if (e.target.id === 'formWa') {
      TS.api('POST', 'admin/venta-whatsapp', { sku: $('#waSku').value, qty: $('#waCant').value, cliente: $('#waCliente').value, telefono: $('#waTel').value, metodo: $('#waMetodo').value })
        .then(function (r) { TS.aviso('Venta ' + r.pedido.ref + ' registrada. Inventario descontado.', 'ok'); document.activeElement.blur(); render(); })
        .catch(manejarError);
    }
  });

  function entrar() { $('#vistaLogin').classList.add('oculto'); $('#vistaApp').classList.remove('oculto'); render(); }
  TS.iniciar().then(function (modo) {
    if (modo === 'demo') $('#franjaDemo').classList.remove('oculto');
    if (TS.almacen.get('teestyle_admin_token')) TS.api('GET', 'admin/resumen').then(entrar).catch(function () { salir(); });
  });
  setInterval(function () {
    if ($('#vistaApp').classList.contains('oculto')) return;
    render(true);
    var s = Math.round((Date.now() - ultima) / 1000);
    $('#vivo').textContent = 'Actualizado hace ' + s + ' s · se refresca cada 3 s';
  }, 3000);
})();
