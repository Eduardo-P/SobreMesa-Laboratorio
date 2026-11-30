/* SobreMesa · vista del comensal: sondeo de /c/estado cada 3 s (decisión T5) y marcas sin recargar. */
(function () {
  var csrfToken = document.querySelector('meta[name="_csrf"]').content;
  var csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
  var ocupado = false;

  function soles(c) {
    var s = c < 0 ? '-' : '';
    c = Math.abs(c);
    var e = Math.floor(c / 100).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
    var d = (c % 100).toString().padStart(2, '0');
    return 'S/ ' + s + e + ',' + d;
  }

  function texto(id, valor) {
    var el = document.getElementById(id);
    if (el) { el.textContent = valor; }
  }

  function mensaje(m) {
    var el = document.getElementById('cuenta-mensaje');
    el.textContent = m || '';
    el.style.display = m ? 'block' : 'none';
  }

  function pintarItems(e) {
    var cont = document.getElementById('cuenta-items');
    cont.innerHTML = '';
    var consumo = e.modo === 'CONSUMO';
    var abierta = e.estado === 'EN_DIVISION' || e.estado === 'EN_PAGO';
    e.items.forEach(function (i) {
      var fila = document.createElement('div');
      fila.className = 'item';
      fila.id = 'item-' + i.id;
      if (consumo) {
        var b = document.createElement('button');
        b.type = 'button';
        b.id = 'item-marcar-' + i.id;
        b.className = 'marca' + (i.marcadoPorMi ? ' si' : '');
        b.setAttribute('aria-pressed', i.marcadoPorMi ? 'true' : 'false');
        b.setAttribute('aria-label', (i.marcadoPorMi ? 'Desmarcar ' : 'Marcar ') + i.nombre);
        var tomadoPorOtro = !i.compartible && i.marcadoPor.length > 0 && !i.marcadoPorMi;
        b.disabled = !abierta || i.congelado || tomadoPorOtro;
        b.onclick = function () { marcar(i.id, !i.marcadoPorMi); };
        fila.appendChild(b);
      }
      var nom = document.createElement('div');
      nom.className = 'nom';
      nom.textContent = i.nombre + ' ';
      if (i.compartible) {
        var t = document.createElement('span');
        t.className = 'tag';
        t.textContent = 'compartible';
        nom.appendChild(t);
      }
      if (consumo) {
        var quien = document.createElement('small');
        quien.id = 'item-quien-' + i.id;
        quien.textContent = i.marcadoPor.length ? i.marcadoPor.join(', ') : 'Nadie aún';
        if (i.congelado) { quien.textContent += ' · en pago'; }
        nom.appendChild(quien);
      }
      fila.appendChild(nom);
      var precio = document.createElement('div');
      precio.className = 'num';
      precio.innerHTML = '<b>' + soles(i.precioCentimos) + '</b>' +
        (i.marcadoPorMi && i.miCuotaCentimos !== i.precioCentimos ? '<br><small id="item-cuota-' + i.id + '">tú: ' + soles(i.miCuotaCentimos) + '</small>' : '');
      fila.appendChild(precio);
      cont.appendChild(fila);
    });
  }

  function pintarEstados(e) {
    var cont = document.getElementById('cuenta-estados');
    cont.innerHTML = '';
    var estilo = { PAGADO: ['ok', '✓ pagó'], POR_CONFIRMAR: ['amb', '⏳ por confirmar'], PENDIENTE: ['pen', '○ pendiente'] };
    e.comensales.forEach(function (c, i) {
      var t = document.createElement('span');
      var s = estilo[c.estadoPago] || estilo.PENDIENTE;
      t.className = 'tag ' + s[0];
      t.id = 'cuenta-estado-' + (i + 1);
      t.textContent = c.alias + ' · ' + s[1];
      cont.appendChild(t);
    });
  }

  function pintar(e) {
    pintarItems(e);
    pintarEstados(e);
    texto('cuenta-mi-parte', soles(e.miParteCentimos));
    texto('cuenta-por-pagar', soles(e.porPagarCentimos));
    texto('cuenta-saldo', soles(e.saldoCentimos));
    texto('cuenta-sin-marcar', soles(e.sinAsignarCentimos));
    texto('cuenta-total', soles(e.totalCentimos));
    document.getElementById('cuenta-fila-sin-marcar').style.display = e.modo === 'CONSUMO' ? 'flex' : 'none';
    var hayLibres = e.modo === 'CONSUMO' && e.sinAsignarCentimos > 0;
    document.getElementById('cuenta-form-repartir').style.display = hayLibres ? 'block' : 'none';
    var pagada = e.estado === 'PAGADA' || e.estado === 'CERRADA';
    document.getElementById('cuenta-pagada').style.display = pagada ? 'block' : 'none';
    var pagar = document.getElementById('cuenta-pagar');
    var puedePagar = !pagada && e.modo !== null && e.porPagarCentimos > 0 && !e.tengoPagoPendiente;
    pagar.style.display = puedePagar ? 'block' : 'none';
    var modo = document.getElementById('cuenta-modo');
    if (modo && !e.puedeCambiarModo && e.modo !== null) { modo.style.display = 'none'; }
  }

  function cargar() {
    return fetch('/c/estado', { headers: { 'Accept': 'application/json' } })
      .then(function (r) { if (!r.ok) { throw new Error('estado ' + r.status); } return r.json(); })
      .then(pintar)
      .catch(function () { /* se reintenta en el siguiente ciclo */ });
  }

  function marcar(id, si) {
    if (ocupado) { return; }
    ocupado = true;
    var h = {};
    h[csrfHeader] = csrfToken;
    fetch('/c/items/' + id + (si ? '/marcar' : '/desmarcar'), { method: 'POST', headers: h })
      .then(function (r) { return r.json().then(function (j) { return { ok: r.ok, j: j }; }); })
      .then(function (res) { mensaje(res.ok ? '' : res.j.mensaje); })
      .catch(function () { mensaje('No se pudo registrar la marca. Revisa tu conexión.'); })
      .then(function () { ocupado = false; return cargar(); });
  }

  cargar();
  setInterval(function () { if (!ocupado) { cargar(); } }, 3000);
})();
