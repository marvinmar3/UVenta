// Favoritos: el corazón guarda o quita sin recargar la página.
// Sin JavaScript el formulario se envía normal y el servidor regresa a la misma página.
(function () {
  'use strict';

  function pintar(form, activo) {
    var boton = form.querySelector('.uv-fav');
    var icono = boton.querySelector('.bi');
    var texto = boton.querySelector('.uv-fav__txt');
    var etiqueta = activo ? 'Quitar de favoritos' : 'Guardar en favoritos';
    boton.classList.toggle('is-on', activo);
    boton.setAttribute('aria-pressed', String(activo));
    boton.setAttribute('aria-label', etiqueta);
    boton.title = etiqueta;
    icono.classList.toggle('bi-heart-fill', activo);
    icono.classList.toggle('bi-heart', !activo);
    if (texto) texto.textContent = activo ? 'Guardado' : 'Guardar';
    form.querySelector('input[name=guardar]').value = String(!activo);
  }

  // En /favoritos, al quitar uno se retira su tarjeta.
  function retirarTarjeta(form) {
    var lista = document.getElementById('favLista');
    if (!lista) return;
    var col = form.closest('.col');
    if (col) col.remove();
    var cuenta = document.getElementById('favCuenta');
    var restantes = lista.querySelectorAll('.uv-card').length;
    if (cuenta) cuenta.textContent = restantes;
    if (!restantes) {
      lista.remove();
      if (cuenta) cuenta.remove();
      var vacio = document.getElementById('favVacio');
      if (vacio) vacio.hidden = false;
    }
  }

  document.addEventListener('submit', function (e) {
    var form = e.target;
    if (!form.classList || !form.classList.contains('uv-fav-form')) return;
    e.preventDefault();
    if (form.dataset.ocupado) return;

    var guardar = form.querySelector('input[name=guardar]').value === 'true';
    form.dataset.ocupado = '1';
    pintar(form, guardar); // respuesta inmediata; se revierte si falla

    fetch(form.action, {
      method: 'POST',
      body: formDatos(form, guardar),
      headers: { 'X-Requested-With': 'fetch', 'Accept': 'application/json' },
      credentials: 'same-origin',
      redirect: 'manual'
    }).then(function (r) {
      if (r.type === 'opaqueredirect' || r.status === 401) { location.href = '/login'; return null; }
      if (!r.ok) throw new Error(r.status);
      return r.json();
    }).then(function (d) {
      if (!d) return;
      pintar(form, d.favorito);
      if (!d.favorito) retirarTarjeta(form);
    }).catch(function () {
      pintar(form, !guardar);
    }).finally(function () {
      delete form.dataset.ocupado;
    });
  });

  // Datos a enviar: el valor de "guardar" antes de repintar, más el token CSRF del formulario.
  function formDatos(form, guardar) {
    var d = new FormData(form);
    d.set('guardar', String(guardar));
    return d;
  }
})();
