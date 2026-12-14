/*
 * TeeStyle Co. — Prototipo funcional (v0.2)
 * Núcleo de la lógica de negocio. Lo usan:
 *   - server.js (Node.js) para atender la API REST.
 *   - el navegador en "modo demo" (sin servidor), guardando los datos en localStorage.
 * Todas las operaciones son síncronas: en Node.js el bucle de eventos atiende una
 * petición a la vez, así que la reserva de existencias no se puede intercalar con otra.
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.TeeCore = factory();
})(typeof self !== 'undefined' ? self : this, function () {
  'use strict';

  var RESERVA_MIN = 15;            // minutos que dura una reserva de carrito
  var PRECIO_PERSONALIZADA = 55000;
  var STOCK_BAJO = 3;
  var ADMIN_USER = 'admin';
  var ADMIN_PASS = 'teestyle2026';

  var TALLAS = ['S', 'M', 'L', 'XL'];

  function seed() {
    function variantes(prefijo, colores, stocks) {
      var v = [];
      colores.forEach(function (c, ci) {
        TALLAS.forEach(function (t, ti) {
          v.push({ sku: prefijo + '-' + c.toUpperCase().slice(0, 3) + '-' + t, talla: t, color: c, stock: stocks[ci][ti], reservado: 0 });
        });
      });
      return v;
    }
    var productos = [
      { id: 'P01', nombre: 'Montaña Andina', coleccion: 'Raíces', tipo: 'catalogo', precio: 59000, diseno: 'montana',
        descripcion: 'Cordillera en línea fina. Algodón peinado 180 g.', variantes: variantes('MON', ['Blanco', 'Negro'], [[6, 9, 8, 4], [5, 7, 6, 3]]) },
      { id: 'P02', nombre: 'Café de Origen', coleccion: 'Raíces', tipo: 'catalogo', precio: 59000, diseno: 'cafe',
        descripcion: 'Homenaje a la zona cafetera. Estampado en serigrafía.', variantes: variantes('CAF', ['Arena', 'Blanco'], [[4, 6, 6, 2], [3, 5, 4, 2]]) },
      { id: 'P03', nombre: 'Bogotá Lluvia', coleccion: 'Ciudades', tipo: 'catalogo', precio: 62000, diseno: 'lluvia',
        descripcion: 'Para los días de sombrilla y tinto.', variantes: variantes('BOG', ['Gris'], [[5, 8, 7, 3]]) },
      { id: 'P04', nombre: 'Colibrí', coleccion: 'Fauna', tipo: 'catalogo', precio: 62000, diseno: 'colibri',
        descripcion: 'Ilustración original a tres tintas.', variantes: variantes('COL', ['Blanco', 'Verde'], [[4, 6, 5, 2], [2, 4, 3, 1]]) },
      { id: 'P05', nombre: 'Noche de Barranquilla', coleccion: 'Edición limitada', tipo: 'limitada', precio: 79000, diseno: 'carnaval',
        descripcion: 'Edición limitada y numerada. Cuando se acaba, no vuelve.', variantes: variantes('BAQ', ['Negro'], [[2, 10, 4, 2]]) },
      { id: 'P06', nombre: 'Ciclovía', coleccion: 'Edición limitada', tipo: 'limitada', precio: 79000, diseno: 'bici',
        descripcion: 'Edición limitada de domingo. 20 unidades en total.', variantes: variantes('CIC', ['Blanco'], [[4, 7, 6, 3]]) }
    ];
    var prendaLisa = [];
    ['Blanco', 'Negro', 'Gris'].forEach(function (c) {
      TALLAS.forEach(function (t, i) {
        prendaLisa.push({ sku: 'LISA-' + c.toUpperCase().slice(0, 3) + '-' + t, talla: t, color: c, stock: [8, 12, 10, 5][i], reservado: 0 });
      });
    });
    var ahora = Date.now();
    var dia = 86400000;
    // Algunos pedidos históricos para que el panel y los reportes no aparezcan vacíos
    var pedidos = [
      pedidoHistorico('TS-10021', 'Laura Gómez', 'web', [['MON-BLA-M', 'Montaña Andina', 'M', 'Blanco', 1, 59000]], ahora - 6 * dia, 'despachado', 'CARD'),
      pedidoHistorico('TS-10022', 'Andrés Ríos', 'whatsapp', [['COL-BLA-L', 'Colibrí', 'L', 'Blanco', 2, 62000]], ahora - 5 * dia, 'despachado', 'TRANSFERENCIA'),
      pedidoHistorico('TS-10023', 'Camila Pérez', 'web', [['CAF-ARE-S', 'Café de Origen', 'S', 'Arena', 1, 59000], ['BOG-GRI-M', 'Bogotá Lluvia', 'M', 'Gris', 1, 62000]], ahora - 3 * dia, 'despachado', 'PSE'),
      pedidoHistorico('TS-10024', 'Julián Mora', 'web', [['CIC-BLA-M', 'Ciclovía', 'M', 'Blanco', 1, 79000]], ahora - 2 * dia, 'pagado', 'NEQUI'),
      pedidoHistorico('TS-10025', 'Sara Vélez', 'whatsapp', [['MON-NEG-L', 'Montaña Andina', 'L', 'Negro', 1, 59000]], ahora - 1 * dia, 'pagado', 'TRANSFERENCIA')
    ];
    return {
      version: 2,
      productos: productos,
      prendaLisa: prendaLisa,
      carritos: {},
      pedidos: pedidos,
      eventosProcesados: {},
      movimientos: [],
      consecutivo: 10026,
      sesiones: {}
    };
  }

  function pedidoHistorico(ref, nombre, canal, items, fecha, estado, metodo) {
    var lineas = items.map(function (i, k) {
      return { lineId: 'L' + k, tipo: 'producto', sku: i[0], nombre: i[1], talla: i[2], color: i[3], qty: i[4], precio: i[5] };
    });
    var total = lineas.reduce(function (s, l) { return s + l.qty * l.precio; }, 0);
    return {
      id: ref, ref: ref, canal: canal, fecha: fecha, estado: estado, items: lineas, total: total,
      cliente: { nombre: nombre, email: '', telefono: '', direccion: '', ciudad: 'Medellín' },
      pago: { metodo: metodo, estado: 'APPROVED', transaccionId: 'HIST-' + ref, fecha: fecha },
      cartId: null, historial: [{ fecha: fecha, texto: 'Pedido registrado (dato de ejemplo)' }]
    };
  }

  function createStore(opts) {
    opts = opts || {};
    var load = opts.load || function () { return null; };
    var save = opts.save || function () {};
    var now = opts.now || function () { return Date.now(); };
    var firmar = opts.firmar || function (s) { return hashSimple(s); };
    var secreto = opts.secretoEventos || 'test_events_teestyle_demo';
    var reservaMs = (opts.reservaSegundos || RESERVA_MIN * 60) * 1000;
    var db = load();
    if (!db || db.version !== 2) { db = seed(); save(db); }

    // ---------- utilidades ----------
    function ok(data, status) { return { status: status || 200, body: data }; }
    function err(status, mensaje, extra) { var b = { error: mensaje }; if (extra) for (var k in extra) b[k] = extra[k]; return { status: status, body: b }; }
    function uid(p) { return p + Math.random().toString(36).slice(2, 8).toUpperCase() + Date.now().toString(36).slice(-3).toUpperCase(); }
    function buscarVariante(sku) {
      for (var i = 0; i < db.productos.length; i++) {
        var p = db.productos[i];
        for (var j = 0; j < p.variantes.length; j++) if (p.variantes[j].sku === sku) return { producto: p, variante: p.variantes[j] };
      }
      return null;
    }
    function buscarLisa(sku) { for (var i = 0; i < db.prendaLisa.length; i++) if (db.prendaLisa[i].sku === sku) return db.prendaLisa[i]; return null; }
    function itemInventario(sku) { var v = buscarVariante(sku); return v ? v.variante : buscarLisa(sku); }
    function disponible(item) { return item.stock - item.reservado; }
    function mov(sku, cantidad, motivo, ref) { db.movimientos.unshift({ fecha: now(), sku: sku, cantidad: cantidad, motivo: motivo, ref: ref || '' }); if (db.movimientos.length > 300) db.movimientos.length = 300; }

    // ---------- reservas ----------
    // Reserva atómica: solo descuenta del disponible si alcanza. Devuelve false si no hay.
    function reservar(sku, qty) {
      var it = itemInventario(sku);
      if (!it || qty <= 0) return false;
      if (disponible(it) < qty) return false;
      it.reservado += qty;
      return true;
    }
    function liberar(sku, qty) { var it = itemInventario(sku); if (it) it.reservado = Math.max(0, it.reservado - qty); }
    function confirmar(sku, qty, ref) {
      var it = itemInventario(sku);
      if (!it) return;
      it.reservado = Math.max(0, it.reservado - qty);
      it.stock = Math.max(0, it.stock - qty);
      mov(sku, -qty, 'Venta web', ref);
    }
    function skuInventario(linea) { return linea.tipo === 'personalizada' ? linea.skuLisa : linea.sku; }

    function liberarCarrito(c, motivo) {
      if (!c || c.estado !== 'activo' && c.estado !== 'en_pago') return;
      c.items.forEach(function (l) { liberar(skuInventario(l), l.qty); });
      c.estado = 'liberado';
      c.motivoLiberacion = motivo;
    }

    function barrer() {
      var t = now(), cambios = false;
      Object.keys(db.carritos).forEach(function (id) {
        var c = db.carritos[id];
        if ((c.estado === 'activo' || c.estado === 'en_pago') && c.expira <= t) {
          liberarCarrito(c, 'Reserva vencida (' + RESERVA_MIN + ' min)');
          if (c.pedidoRef) {
            var p = pedidoPorRef(c.pedidoRef);
            if (p && p.estado === 'pendiente_pago') { p.estado = 'cancelado'; p.historial.push({ fecha: t, texto: 'Cancelado: el pago no se completó en ' + RESERVA_MIN + ' minutos. Se liberaron las unidades.' }); }
          }
          cambios = true;
        }
        // limpieza de carritos viejos
        if (c.estado !== 'activo' && c.estado !== 'en_pago' && t - c.expira > 86400000) { delete db.carritos[id]; cambios = true; }
      });
      Object.keys(db.sesiones).forEach(function (k) { if (db.sesiones[k] < t) { delete db.sesiones[k]; cambios = true; } });
      return cambios;
    }

    function vistaCarrito(c) {
      if (!c) return null;
      var total = c.items.reduce(function (s, l) { return s + l.qty * l.precio; }, 0);
      return { id: c.id, estado: c.estado, expira: c.expira, segundosRestantes: Math.max(0, Math.round((c.expira - now()) / 1000)), items: c.items, total: total, motivoLiberacion: c.motivoLiberacion || null, pedidoRef: c.pedidoRef || null };
    }

    function pedidoPorRef(ref) { for (var i = 0; i < db.pedidos.length; i++) if (db.pedidos[i].ref === ref || db.pedidos[i].id === ref) return db.pedidos[i]; return null; }

    function vistaProductos() {
      return db.productos.map(function (p) {
        return {
          id: p.id, nombre: p.nombre, coleccion: p.coleccion, tipo: p.tipo, precio: p.precio, diseno: p.diseno, descripcion: p.descripcion,
          variantes: p.variantes.map(function (v) { return { sku: v.sku, talla: v.talla, color: v.color, disponible: disponible(v) }; })
        };
      });
    }

    // ---------- tienda ----------
    function agregarAlCarrito(b) {
      var qty = parseInt(b.qty || 1, 10);
      if (!(qty >= 1 && qty <= 5)) return err(400, 'La cantidad debe estar entre 1 y 5.');
      var c = b.cartId && db.carritos[b.cartId];
      if (c && c.estado !== 'activo') c = null;
      if (!c) { c = { id: uid('C'), estado: 'activo', items: [], creado: now(), expira: now() + reservaMs }; db.carritos[c.id] = c; }
      var linea;
      if (b.personalizada) {
        var a = b.arte || {};
        var talla = a.talla, color = a.color;
        var skuLisa = 'LISA-' + String(color || '').toUpperCase().slice(0, 3) + '-' + talla;
        var lisa = buscarLisa(skuLisa);
        if (!lisa) return err(400, 'Combinación de talla y color no disponible para personalizar.');
        if (!a.texto && !a.imagen) return err(400, 'Escribe un texto o sube una imagen para personalizar.');
        if (a.imagen && a.imagen.length > 700000) return err(400, 'La imagen es muy pesada. Usa una de menos de 500 KB.');
        if (!reservar(skuLisa, qty)) return err(409, 'Ya no quedan camisetas lisas ' + color + ' talla ' + talla + ' para personalizar.', { codigo: 'SIN_EXISTENCIAS', disponible: disponible(lisa) });
        linea = { lineId: uid('L'), tipo: 'personalizada', sku: 'PERS-' + skuLisa, skuLisa: skuLisa, nombre: 'Camiseta personalizada', talla: talla, color: color, qty: qty, precio: PRECIO_PERSONALIZADA,
          arte: { texto: String(a.texto || '').slice(0, 40), colorTexto: a.colorTexto || '#1d1b2f', imagen: a.imagen || null, posicion: a.posicion || 'centro' } };
      } else {
        var f = buscarVariante(b.sku);
        if (!f) return err(404, 'Producto no encontrado.');
        if (!reservar(b.sku, qty)) return err(409, 'Lo sentimos: ya no quedan unidades de ' + f.producto.nombre + ' talla ' + f.variante.talla + '.', { codigo: 'SIN_EXISTENCIAS', disponible: disponible(f.variante) });
        linea = { lineId: uid('L'), tipo: 'producto', sku: b.sku, productoId: f.producto.id, nombre: f.producto.nombre, talla: f.variante.talla, color: f.variante.color, qty: qty, precio: f.producto.precio, diseno: f.producto.diseno };
      }
      c.items.push(linea);
      c.expira = now() + reservaMs; // cada acción renueva la reserva
      save(db);
      return ok({ cartId: c.id, carrito: vistaCarrito(c) }, 201);
    }

    function quitarDelCarrito(cartId, lineId) {
      var c = db.carritos[cartId];
      if (!c || c.estado !== 'activo') return err(404, 'El carrito ya no está activo.');
      var idx = -1;
      c.items.forEach(function (l, i) { if (l.lineId === lineId) idx = i; });
      if (idx < 0) return err(404, 'Línea no encontrada.');
      var l = c.items.splice(idx, 1)[0];
      liberar(skuInventario(l), l.qty);
      save(db);
      return ok({ carrito: vistaCarrito(c) });
    }

    function checkout(b) {
      var c = db.carritos[b.cartId];
      if (!c) return err(404, 'Carrito no encontrado.');
      if (c.estado === 'liberado') return err(410, 'Tu reserva venció y las unidades se liberaron. Vuelve a agregarlas al carrito.');
      if (c.estado !== 'activo') return err(409, 'Este carrito ya tiene un pedido en curso.', { pedidoRef: c.pedidoRef });
      if (!c.items.length) return err(400, 'El carrito está vacío.');
      var cl = b.cliente || {};
      var faltan = ['nombre', 'email', 'telefono', 'direccion', 'ciudad'].filter(function (k) { return !String(cl[k] || '').trim(); });
      if (faltan.length) return err(400, 'Faltan datos: ' + faltan.join(', ') + '.');
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(cl.email)) return err(400, 'El correo no es válido.');
      var ref = 'TS-' + (db.consecutivo++);
      var total = c.items.reduce(function (s, l) { return s + l.qty * l.precio; }, 0);
      var tienePers = c.items.some(function (l) { return l.tipo === 'personalizada'; });
      var p = {
        id: ref, ref: ref, canal: 'web', fecha: now(), estado: 'pendiente_pago', items: JSON.parse(JSON.stringify(c.items)), total: total,
        cliente: { nombre: cl.nombre.trim(), email: cl.email.trim(), telefono: cl.telefono.trim(), direccion: cl.direccion.trim(), ciudad: cl.ciudad.trim() },
        pago: { metodo: null, estado: 'PENDING', transaccionId: null },
        arte: tienePers ? { estado: 'pendiente', nota: '' } : null,
        cartId: c.id, historial: [{ fecha: now(), texto: 'Pedido creado. Unidades reservadas por ' + RESERVA_MIN + ' minutos mientras se paga.' }]
      };
      db.pedidos.unshift(p);
      c.estado = 'en_pago';
      c.pedidoRef = ref;
      c.expira = now() + reservaMs;
      save(db);
      return ok({ pedido: p, firmaIntegridad: firmar(ref + Math.round(total * 100) + 'COP' + 'integridad_demo') }, 201);
    }

    // ---------- pasarela (simulación sandbox) ----------
    function firmaEvento(ev) {
      var t = ev.data.transaction;
      return firmar(t.id + t.status + t.amount_in_cents + ev.timestamp + secreto);
    }

    // Procesa una notificación de la pasarela. Es idempotente: un evento repetido no hace nada.
    function procesarEvento(ev, firmaRecibida) {
      if (!ev || !ev.data || !ev.data.transaction) return err(400, 'Evento mal formado.');
      if (firmaRecibida !== firmaEvento(ev)) return err(401, 'Firma del evento inválida.');
      if (db.eventosProcesados[ev.id]) return ok({ procesado: false, motivo: 'Evento duplicado: ya se había procesado.' });
      var t = ev.data.transaction;
      var p = pedidoPorRef(t.reference);
      if (!p) return err(404, 'Pedido no encontrado.');
      if (Math.round(p.total * 100) !== t.amount_in_cents) return err(400, 'El monto no coincide con el pedido.');
      db.eventosProcesados[ev.id] = now();
      var c = p.cartId && db.carritos[p.cartId];
      p.pago.metodo = t.payment_method_type;
      p.pago.transaccionId = t.id;
      p.pago.fecha = now();
      if (t.status === 'APPROVED') {
        if (p.estado !== 'pendiente_pago') {
          // el pago llegó tarde (la reserva ya había vencido): se deja para reembolso manual
          p.pago.estado = 'APPROVED';
          p.historial.push({ fecha: now(), texto: 'Pago aprobado después de vencida la reserva. Requiere revisión y reembolso manual.' });
          p.requiereRevision = true;
        } else {
          p.items.forEach(function (l) { confirmar(skuInventario(l), l.qty, p.ref); });
          if (c) c.estado = 'confirmado';
          p.pago.estado = 'APPROVED';
          p.estado = p.arte ? 'arte_pendiente' : 'pagado';
          p.historial.push({ fecha: now(), texto: 'Pago aprobado (' + t.payment_method_type + '). Inventario descontado.' + (p.arte ? ' Arte pendiente de aprobación.' : '') });
        }
      } else if (t.status === 'PENDING') {
        p.pago.estado = 'PENDING';
        p.historial.push({ fecha: now(), texto: 'Pago pendiente de confirmación por el banco (' + t.payment_method_type + ').' });
      } else { // DECLINED, VOIDED, ERROR
        p.pago.estado = t.status;
        if (p.estado === 'pendiente_pago') {
          if (c) liberarCarrito(c, 'Pago ' + t.status);
          p.estado = 'rechazado';
        }
        p.historial.push({ fecha: now(), texto: 'Pago ' + (t.status === 'DECLINED' ? 'rechazado' : t.status) + '. Se liberaron las unidades reservadas.' });
      }
      save(db);
      return ok({ procesado: true, estadoPedido: p.estado });
    }

    function construirEvento(ref, metodo, estado, eventId) {
      var p = pedidoPorRef(ref);
      if (!p) return null;
      var ev = {
        id: eventId || uid('EV'), event: 'transaction.updated', timestamp: now(),
        data: { transaction: { id: uid('TX'), reference: p.ref, status: estado, payment_method_type: metodo, amount_in_cents: Math.round(p.total * 100), currency: 'COP' } }
      };
      return { evento: ev, firma: firmaEvento(ev) };
    }

    function simularPago(b) {
      var p = pedidoPorRef(b.ref);
      if (!p) return err(404, 'Pedido no encontrado.');
      if (p.estado !== 'pendiente_pago') return err(409, 'Este pedido ya no está esperando pago (estado: ' + p.estado + ').');
      var metodo = b.metodo || 'CARD';
      var estado;
      if (metodo === 'CARD') {
        var num = String(b.tarjeta || '').replace(/\s/g, '');
        if (num === '4242424242424242') estado = 'APPROVED';
        else if (num === '4111111111111111') estado = 'DECLINED';
        else return err(400, 'Usa una tarjeta de prueba: 4242 4242 4242 4242 (aprobada) o 4111 1111 1111 1111 (rechazada).');
      } else if (metodo === 'PSE' || metodo === 'NEQUI') {
        estado = b.resultado === 'rechazado' ? 'DECLINED' : 'APPROVED';
      } else return err(400, 'Medio de pago no soportado.');
      var e = construirEvento(p.ref, metodo, estado);
      var r = procesarEvento(e.evento, e.firma);
      return ok({ estado: estado, resultado: r.body, pedido: pedidoPorRef(p.ref) });
    }

    // ---------- administración ----------
    function login(b) {
      if (b.usuario === ADMIN_USER && b.clave === ADMIN_PASS) {
        var tk = uid('T') + uid('K');
        db.sesiones[tk] = now() + 8 * 3600000;
        save(db);
        return ok({ token: tk, nombre: 'Propietaria TeeStyle' });
      }
      return err(401, 'Usuario o clave incorrectos.');
    }
    function autorizado(h) { var tk = h && (h['x-admin-token'] || h['X-Admin-Token']); return !!(tk && db.sesiones[tk] && db.sesiones[tk] > now()); }

    function inventario() {
      var filas = [];
      db.productos.forEach(function (p) {
        p.variantes.forEach(function (v) {
          filas.push({ grupo: 'terminado', sku: v.sku, producto: p.nombre, tipo: p.tipo, talla: v.talla, color: v.color, stock: v.stock, reservado: v.reservado, disponible: disponible(v), bajo: disponible(v) <= STOCK_BAJO });
        });
      });
      db.prendaLisa.forEach(function (v) {
        filas.push({ grupo: 'lisa', sku: v.sku, producto: 'Camiseta lisa (para personalizar)', tipo: 'insumo', talla: v.talla, color: v.color, stock: v.stock, reservado: v.reservado, disponible: disponible(v), bajo: disponible(v) <= STOCK_BAJO });
      });
      return filas;
    }

    function ajustarInventario(b) {
      var it = itemInventario(b.sku);
      if (!it) return err(404, 'SKU no encontrado.');
      var nuevo = parseInt(b.stock, 10);
      if (!(nuevo >= 0 && nuevo <= 999)) return err(400, 'El stock debe ser un número entre 0 y 999.');
      if (nuevo < it.reservado) return err(409, 'No puedes dejar el stock por debajo de lo reservado en carritos (' + it.reservado + ').');
      var delta = nuevo - it.stock;
      it.stock = nuevo;
      mov(b.sku, delta, b.motivo || 'Ajuste manual');
      save(db);
      return ok({ sku: b.sku, stock: it.stock, disponible: disponible(it) });
    }

    function ventaWhatsapp(b) {
      var f = buscarVariante(b.sku);
      if (!f) return err(404, 'Producto no encontrado.');
      var qty = parseInt(b.qty || 1, 10);
      if (!(qty >= 1 && qty <= 20)) return err(400, 'Cantidad no válida.');
      if (!String(b.cliente || '').trim()) return err(400, 'Escribe el nombre del cliente.');
      if (!reservar(b.sku, qty)) return err(409, 'No hay unidades suficientes. Disponible: ' + disponible(f.variante) + '.');
      var ref = 'TS-' + (db.consecutivo++);
      confirmar(b.sku, qty, ref);
      db.movimientos[0].motivo = 'Venta WhatsApp';
      var p = {
        id: ref, ref: ref, canal: 'whatsapp', fecha: now(), estado: 'pagado',
        items: [{ lineId: 'L0', tipo: 'producto', sku: b.sku, nombre: f.producto.nombre, talla: f.variante.talla, color: f.variante.color, qty: qty, precio: f.producto.precio }],
        total: qty * f.producto.precio, cliente: { nombre: String(b.cliente).trim(), email: '', telefono: String(b.telefono || ''), direccion: '', ciudad: '' },
        pago: { metodo: b.metodo || 'TRANSFERENCIA', estado: 'APPROVED', transaccionId: 'MANUAL-' + ref, fecha: now() },
        arte: null, cartId: null, historial: [{ fecha: now(), texto: 'Venta registrada desde WhatsApp por el equipo. Inventario descontado.' }]
      };
      db.pedidos.unshift(p);
      save(db);
      return ok({ pedido: p }, 201);
    }

    var TRANSICIONES = { pagado: ['en_produccion', 'despachado'], arte_pendiente: [], en_produccion: ['despachado'], despachado: ['entregado'] };
    function cambiarEstado(id, b) {
      var p = pedidoPorRef(id);
      if (!p) return err(404, 'Pedido no encontrado.');
      var permitidos = TRANSICIONES[p.estado] || [];
      if (permitidos.indexOf(b.estado) < 0) return err(409, 'No se puede pasar de "' + p.estado + '" a "' + b.estado + '".');
      p.estado = b.estado;
      if (b.guia) p.guia = String(b.guia);
      p.historial.push({ fecha: now(), texto: 'Estado cambiado a ' + b.estado + (b.guia ? ' (guía ' + b.guia + ')' : '') + '.' });
      save(db);
      return ok({ pedido: p });
    }

    function revisarArte(id, b) {
      var p = pedidoPorRef(id);
      if (!p || !p.arte) return err(404, 'Pedido sin arte para revisar.');
      if (p.estado !== 'arte_pendiente') return err(409, 'El arte solo se revisa cuando el pedido está pagado y pendiente de aprobación.');
      if (b.aprobar) {
        p.arte.estado = 'aprobado';
        p.estado = 'en_produccion';
        p.historial.push({ fecha: now(), texto: 'Arte aprobado. Pedido enviado a estampado.' });
      } else {
        if (!String(b.nota || '').trim()) return err(400, 'Escribe qué debe corregir el cliente.');
        p.arte.estado = 'cambios_solicitados';
        p.arte.nota = String(b.nota).trim();
        p.historial.push({ fecha: now(), texto: 'Se pidieron cambios al cliente: ' + p.arte.nota });
      }
      save(db);
      return ok({ pedido: p });
    }

    function resumen() {
      var t = now(), hoy = new Date(t); hoy.setHours(0, 0, 0, 0);
      var pagados = db.pedidos.filter(function (p) { return p.pago && p.pago.estado === 'APPROVED' && !p.requiereRevision; });
      var ventasHoy = pagados.filter(function (p) { return p.fecha >= hoy.getTime(); });
      var inv = inventario();
      return {
        ventasHoy: ventasHoy.reduce(function (s, p) { return s + p.total; }, 0),
        pedidosHoy: ventasHoy.length,
        ventas7d: pagados.filter(function (p) { return p.fecha >= t - 7 * 86400000; }).reduce(function (s, p) { return s + p.total; }, 0),
        porDespachar: db.pedidos.filter(function (p) { return p.estado === 'pagado' || p.estado === 'en_produccion'; }).length,
        artesPendientes: db.pedidos.filter(function (p) { return p.estado === 'arte_pendiente'; }).length,
        reservasActivas: Object.keys(db.carritos).filter(function (k) { return db.carritos[k].estado === 'activo' || db.carritos[k].estado === 'en_pago'; }).length,
        unidadesReservadas: inv.reduce(function (s, f) { return s + f.reservado; }, 0),
        stockBajo: inv.filter(function (f) { return f.bajo; }),
        movimientos: db.movimientos.slice(0, 8)
      };
    }

    function reportes() {
      var pagados = db.pedidos.filter(function (p) { return p.pago && p.pago.estado === 'APPROVED' && !p.requiereRevision; });
      var porProducto = {}, porCanal = { web: 0, whatsapp: 0 }, porMetodo = {};
      pagados.forEach(function (p) {
        porCanal[p.canal] = (porCanal[p.canal] || 0) + p.total;
        porMetodo[p.pago.metodo] = (porMetodo[p.pago.metodo] || 0) + p.total;
        p.items.forEach(function (l) {
          var k = l.nombre;
          porProducto[k] = porProducto[k] || { producto: k, unidades: 0, valor: 0 };
          porProducto[k].unidades += l.qty; porProducto[k].valor += l.qty * l.precio;
        });
      });
      return {
        totalVentas: pagados.reduce(function (s, p) { return s + p.total; }, 0), pedidos: pagados.length,
        porProducto: Object.keys(porProducto).map(function (k) { return porProducto[k]; }).sort(function (a, b) { return b.valor - a.valor; }),
        porCanal: porCanal, porMetodo: porMetodo
      };
    }

    function conciliacion() {
      return db.pedidos.filter(function (p) { return p.canal === 'web'; }).map(function (p) {
        var cuadra = (p.pago.estado === 'APPROVED') === (['pagado', 'arte_pendiente', 'en_produccion', 'despachado', 'entregado'].indexOf(p.estado) >= 0);
        return { ref: p.ref, fecha: p.fecha, total: p.total, estadoPedido: p.estado, estadoPago: p.pago.estado, metodo: p.pago.metodo, transaccion: p.pago.transaccionId, cuadra: cuadra && !p.requiereRevision };
      });
    }

    // ---------- enrutador (mismo para servidor y modo demo) ----------
    function handle(method, path, body, headers) {
      body = body || {};
      if (barrer()) save(db);
      var m, seg = path.split('?')[0].replace(/\/+$/, '').split('/').slice(1); // ['api', ...]
      if (seg[0] !== 'api') return err(404, 'Ruta no encontrada.');
      var r = seg.slice(1).join('/');
      if (method === 'GET' && r === 'salud') return ok({ ok: true, version: '0.2.0' });
      if (method === 'GET' && r === 'productos') return ok({ productos: vistaProductos(), precioPersonalizada: PRECIO_PERSONALIZADA, reservaMinutos: reservaMs / 60000 });
      if (method === 'GET' && r === 'prenda-lisa') return ok({ prendas: db.prendaLisa.map(function (v) { return { sku: v.sku, talla: v.talla, color: v.color, disponible: disponible(v) }; }) });
      if (method === 'POST' && r === 'carrito') return agregarAlCarrito(body);
      if ((m = r.match(/^carrito\/([^/]+)$/)) && method === 'GET') { var c = db.carritos[m[1]]; return c ? ok({ carrito: vistaCarrito(c) }) : err(404, 'Carrito no encontrado.'); }
      if ((m = r.match(/^carrito\/([^/]+)\/([^/]+)$/)) && method === 'DELETE') return quitarDelCarrito(m[1], m[2]);
      if (method === 'POST' && r === 'checkout') return checkout(body);
      if ((m = r.match(/^pedidos\/([^/]+)$/)) && method === 'GET') { var p = pedidoPorRef(m[1]); return p ? ok({ pedido: p }) : err(404, 'Pedido no encontrado.'); }
      if (method === 'POST' && r === 'pagos/simular') return simularPago(body);
      if (method === 'POST' && r === 'webhooks/pagos') return procesarEvento(body, headers && (headers['x-event-checksum'] || headers['X-Event-Checksum']));
      if (method === 'POST' && r === 'admin/login') return login(body);
      if (r.indexOf('admin/') === 0) {
        if (!autorizado(headers)) return err(401, 'Sesión no válida. Inicia sesión de nuevo.');
        if (method === 'GET' && r === 'admin/resumen') return ok(resumen());
        if (method === 'GET' && r === 'admin/pedidos') return ok({ pedidos: db.pedidos });
        if (method === 'GET' && r === 'admin/inventario') return ok({ inventario: inventario(), movimientos: db.movimientos.slice(0, 40) });
        if (method === 'POST' && r === 'admin/inventario/ajuste') return ajustarInventario(body);
        if (method === 'POST' && r === 'admin/venta-whatsapp') return ventaWhatsapp(body);
        if ((m = r.match(/^admin\/pedidos\/([^/]+)\/estado$/)) && method === 'POST') return cambiarEstado(m[1], body);
        if ((m = r.match(/^admin\/pedidos\/([^/]+)\/arte$/)) && method === 'POST') return revisarArte(m[1], body);
        if (method === 'GET' && r === 'admin/reportes') return ok(reportes());
        if (method === 'GET' && r === 'admin/conciliacion') return ok({ filas: conciliacion() });
        if (method === 'POST' && r === 'admin/reiniciar') { db = seed(); save(db); return ok({ reiniciado: true }); }
      }
      if (method === 'POST' && r === 'pruebas/construir-evento') {
        // Solo para las pruebas automáticas: arma un evento firmado como lo haría la pasarela.
        var e = construirEvento(body.ref, body.metodo || 'CARD', body.estado || 'APPROVED', body.eventId);
        return e ? ok(e) : err(404, 'Pedido no encontrado.');
      }
      if (method === 'POST' && r === 'pruebas/preparar') {
        // Deja un SKU con un stock exacto (para la prueba de concurrencia).
        var it = itemInventario(body.sku); if (!it) return err(404, 'SKU no encontrado.');
        it.stock = parseInt(body.stock, 10); it.reservado = 0; save(db); return ok({ sku: body.sku, stock: it.stock });
      }
      if (method === 'GET' && r.indexOf('pruebas/inventario/') === 0) { var x = itemInventario(r.split('/')[2]); return x ? ok(x) : err(404, 'SKU no encontrado.'); }
      return err(404, 'Ruta no encontrada.');
    }

    return { handle: handle, barrer: function () { if (barrer()) save(db); }, _db: function () { return db; } };
  }

  // Hash no criptográfico para el modo demo del navegador (en el servidor se usa SHA-256).
  function hashSimple(s) {
    var h1 = 0x811c9dc5, h2 = 0x01000193;
    for (var i = 0; i < s.length; i++) { h1 ^= s.charCodeAt(i); h1 = Math.imul(h1, 16777619); h2 = Math.imul(h2 ^ s.charCodeAt(i), 2246822519); }
    return ('00000000' + (h1 >>> 0).toString(16)).slice(-8) + ('00000000' + (h2 >>> 0).toString(16)).slice(-8);
  }

  return { createStore: createStore, TALLAS: TALLAS };
});
