(function () {
  'use strict';
  var form = document.getElementById('formPublicar');
  if (!form) return;

  var radios = document.querySelectorAll('input[name="tipo"]');
  var bloquePrecio = document.getElementById('bloquePrecio');
  var descripcion = document.getElementById('descripcion');
  var contador = document.getElementById('contador');
  var ayuda = {
    VENTA: 'Cuenta el estado, qué incluye y cualquier detalle útil.',
    INTERCAMBIO: 'Describe lo que ofreces y qué te gustaría recibir a cambio.',
    DONACION: 'Cuenta qué regalas y cómo quieres entregarlo.'
  };

  function ajustarTipo() {
    var seleccionado = document.querySelector('input[name="tipo"]:checked');
    var tipo = seleccionado ? seleccionado.value : 'VENTA';
    bloquePrecio.hidden = tipo !== 'VENTA';
    descripcion.placeholder = ayuda[tipo] || '';
  }

  function contar() {
    contador.textContent = descripcion.value.length;
  }

  radios.forEach(function (radio) { radio.addEventListener('change', ajustarTipo); });
  descripcion.addEventListener('input', contar);
  ajustarTipo();
  contar();

  form.addEventListener('submit', function () {
    var boton = document.getElementById('btnPublicar');
    boton.disabled = true;
    boton.innerHTML = '<span class="spinner-border spinner-border-sm" aria-hidden="true"></span> Guardando…';
  });
})();
