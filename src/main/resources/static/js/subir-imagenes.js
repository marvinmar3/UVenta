(function () {
  'use strict';

  var MAX_BYTES = 5 * 1024 * 1024;
  var MIME_TYPES = {
    'image/jpeg': true, 'image/jpg': true, 'image/png': true, 'image/webp': true,
    'image/gif': true, 'image/bmp': true, 'image/avif': true, 'image/heic': true,
    'image/heif': true
  };
  var EXTENSIONS = /\.(jpe?g|png|webp|gif|bmp|avif|heic|heif)$/i;

  document.querySelectorAll('[data-subir-imagenes]').forEach(function (input) {
    var max = parseInt(input.dataset.max || '1', 10);
    var previews = document.querySelector(input.dataset.previews);
    var message = document.querySelector(input.dataset.message);
    var existing = input.dataset.existingSelector
      ? Array.prototype.slice.call(document.querySelectorAll(input.dataset.existingSelector)) : [];
    var archivos = [];
    var convirtiendo = false;

    function aviso(texto) {
      if (!message) return;
      message.textContent = texto || '';
      message.hidden = !texto;
    }

    function capacidad() {
      var guardadas = existing.filter(function (checkbox) { return !checkbox.checked; }).length;
      return Math.max(0, max - guardadas);
    }

    function tipoPermitido(archivo) {
      var tipo = (archivo.type || '').toLowerCase();
      return MIME_TYPES[tipo] === true
        || ((!tipo || tipo === 'application/octet-stream') && EXTENSIONS.test(archivo.name));
    }

    function archivoComo(blob, nombre, tipo) {
      return new File([blob], nombre, { type: tipo, lastModified: Date.now() });
    }

    async function convertirHeic(archivo) {
      if (!/\.(heic|heif)$/i.test(archivo.name)
          && archivo.type.toLowerCase() !== 'image/heic'
          && archivo.type.toLowerCase() !== 'image/heif') return archivo;
      if (typeof window.heic2any !== 'function') {
        throw new Error('No se pudo cargar el conversor HEIC. Intenta guardar la foto como JPG.');
      }
      if (message) {
        message.textContent = 'Convirtiendo foto de iPhone...';
        message.hidden = false;
        message.classList.remove('text-danger');
      }
      var resultado = await window.heic2any({ blob: archivo, toType: 'image/jpeg', quality: 0.85 });
      var blob = Array.isArray(resultado) ? resultado[0] : resultado;
      return archivoComo(blob, archivo.name.replace(/\.(heic|heif)$/i, '.jpg'), 'image/jpeg');
    }

    async function convertirAvif(archivo) {
      if (archivo.type.toLowerCase() !== 'image/avif' && !/\.avif$/i.test(archivo.name)) return archivo;
      var bitmap;
      try {
        bitmap = await createImageBitmap(archivo);
      } catch (error) {
        throw new Error('Este navegador no pudo convertir la imagen AVIF. Guárdala como JPG e inténtalo de nuevo.');
      }
      var canvas = document.createElement('canvas');
      canvas.width = bitmap.width;
      canvas.height = bitmap.height;
      var context = canvas.getContext('2d');
      if (!context) {
        bitmap.close();
        throw new Error('No se pudo preparar la imagen AVIF. Guárdala como JPG e inténtalo de nuevo.');
      }
      context.drawImage(bitmap, 0, 0);
      bitmap.close();
      var blob = await new Promise(function (resolve) {
        canvas.toBlob(resolve, 'image/jpeg', 0.88);
      });
      if (!blob) throw new Error('No se pudo convertir la imagen AVIF a JPG.');
      return archivoComo(blob, archivo.name.replace(/\.avif$/i, '.jpg'), 'image/jpeg');
    }

    function sincronizar() {
      var transferencia = new DataTransfer();
      archivos.forEach(function (archivo) { transferencia.items.add(archivo); });
      input.files = transferencia.files;
    }

    function dibujar() {
      if (!previews) return;
      previews.querySelectorAll('img[data-object-url]').forEach(function (img) {
        URL.revokeObjectURL(img.dataset.objectUrl);
      });
      previews.innerHTML = '';
      archivos.forEach(function (archivo, indice) {
        var caja = document.createElement('div');
        caja.className = 'uv-thumb';
        var imagen = document.createElement('img');
        imagen.alt = 'Vista previa de ' + archivo.name;
        imagen.dataset.objectUrl = URL.createObjectURL(archivo);
        imagen.src = imagen.dataset.objectUrl;
        var quitar = document.createElement('button');
        quitar.type = 'button';
        quitar.className = 'uv-thumb__remove';
        quitar.setAttribute('aria-label', 'Quitar ' + archivo.name);
        quitar.innerHTML = '<i class="bi bi-x-lg"></i>';
        quitar.addEventListener('click', function () {
          archivos.splice(indice, 1);
          sincronizar();
          dibujar();
          aviso('');
        });
        caja.appendChild(imagen);
        caja.appendChild(quitar);
        previews.appendChild(caja);
      });
    }

    input.addEventListener('change', async function () {
      if (convirtiendo) return;
      convirtiendo = true;
      input.disabled = true;
      var rechazadas = [];
      var seleccionadas = Array.prototype.slice.call(input.files);
      try {
        for (var i = 0; i < seleccionadas.length; i++) {
          if (archivos.length >= capacidad()) {
            rechazadas.push('Máximo ' + max + ' imagen(es) en total');
            break;
          }
          var original = seleccionadas[i];
          if (!tipoPermitido(original)) {
            rechazadas.push(original.name + ': formato no compatible');
            continue;
          }
          if (original.size > MAX_BYTES) {
            rechazadas.push(original.name + ': supera los 5 MB');
            continue;
          }
          try {
            var archivo = await convertirHeic(original);
            archivo = await convertirAvif(archivo);
            if (archivo.size > MAX_BYTES) {
              rechazadas.push(original.name + ': supera los 5 MB después de convertir');
              continue;
            }
            archivos.push(archivo);
          } catch (error) {
            rechazadas.push(error.message || (original.name + ': no se pudo convertir'));
          }
        }
        sincronizar();
        dibujar();
        aviso(rechazadas.length ? Array.from(new Set(rechazadas)).join('; ') : '');
        if (message) message.classList.toggle('text-danger', rechazadas.length > 0);
      } finally {
        convirtiendo = false;
        input.disabled = false;
      }
    });

    existing.forEach(function (checkbox) {
      checkbox.addEventListener('change', function () {
        var maximo = capacidad();
        if (archivos.length > maximo) {
          archivos = archivos.slice(0, maximo);
          sincronizar();
          dibujar();
          aviso('Quitamos las últimas imágenes para respetar el máximo de ' + max + '.');
        }
      });
    });

    var form = input.closest('form');
    if (form) {
      form.addEventListener('submit', function (event) {
        if (convirtiendo) {
          event.preventDefault();
          event.stopImmediatePropagation();
          aviso('Espera a que terminen de convertir las imágenes.');
        }
      });
    }
  });
})();
