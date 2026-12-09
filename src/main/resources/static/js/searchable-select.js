/* ============================================================================
   FLUITRONIC S.A.C. — Combobox Buscable Flotante (Portal en document.body)
   Evita cualquier recorte dentro de tarjetas, tablas o modales.
   ============================================================================ */
(function () {
  'use strict';

  var instanciaAbierta = null;

  function normalizarTexto(txt) {
    return String(txt || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .trim();
  }

  function mejorarSelect(selectEl) {
    if (!selectEl || selectEl.dataset.flSearchEnhanced === 'true') return;
    if (selectEl.getAttribute('data-no-search') === 'true' || selectEl.multiple) return;

    selectEl.dataset.flSearchEnhanced = 'true';

    var wrapper = document.createElement('div');
    wrapper.className = 'fl-ss-wrapper';
    selectEl.parentNode.insertBefore(wrapper, selectEl);
    wrapper.appendChild(selectEl);
    selectEl.classList.add('fl-ss-native-hidden');
    selectEl.tabIndex = -1;

    var trigger = document.createElement('button');
    trigger.type = 'button';
    trigger.className = 'fl-ss-trigger';
    trigger.setAttribute('aria-haspopup', 'listbox');
    trigger.setAttribute('aria-expanded', 'false');

    var labelSpan = document.createElement('span');
    labelSpan.className = 'fl-ss-label';
    var caret = document.createElement('span');
    caret.className = 'fl-ss-caret';
    caret.setAttribute('aria-hidden', 'true');
    trigger.appendChild(labelSpan);
    trigger.appendChild(caret);

    // Dropdown flotante montado en document.body (portal)
    var dropdown = document.createElement('div');
    dropdown.className = 'fl-ss-dropdown';

    var searchBox = document.createElement('div');
    searchBox.className = 'fl-ss-search-box';
    var searchInput = document.createElement('input');
    searchInput.type = 'search';
    searchInput.className = 'fl-ss-search-input';
    searchInput.autocomplete = 'off';
    searchInput.placeholder = selectEl.getAttribute('data-placeholder') || 'Escribe para buscar...';

    var metaBar = document.createElement('div');
    metaBar.className = 'fl-ss-meta-bar';
    var countSpan = document.createElement('span');
    countSpan.className = 'mono';
    var hintSpan = document.createElement('span');
    hintSpan.textContent = '↑↓ navegar · Enter elegir';
    metaBar.appendChild(countSpan);
    metaBar.appendChild(hintSpan);

    searchBox.appendChild(searchInput);
    searchBox.appendChild(metaBar);

    var optionsList = document.createElement('ul');
    optionsList.className = 'fl-ss-options';
    optionsList.setAttribute('role', 'listbox');

    var permiteCrearProveedor = selectEl.getAttribute('data-create-provider') === 'true';
    var footerBox = null;
    var createBtn = null;
    if (permiteCrearProveedor) {
      footerBox = document.createElement('div');
      footerBox.className = 'fl-ss-footer';
      createBtn = document.createElement('button');
      createBtn.type = 'button';
      createBtn.className = 'fl-ss-create-btn';
      createBtn.textContent = '+ Crear nuevo proveedor';
      createBtn.addEventListener('mousedown', function (ev) {
        ev.preventDefault();
        var textoBuscado = (searchInput.value || '').trim();
        cerrarDropdown();
        if (typeof window.abrirModalProveedorRapido === 'function') {
          window.abrirModalProveedorRapido(selectEl, textoBuscado);
        } else if (typeof window.abrirModalProveedor === 'function') {
          window.abrirModalProveedor(null);
        }
      });
      footerBox.appendChild(createBtn);
    }

    dropdown.appendChild(searchBox);
    dropdown.appendChild(optionsList);
    if (footerBox) dropdown.appendChild(footerBox);
    wrapper.appendChild(trigger);
    document.body.appendChild(dropdown);

    var highlightedIdx = -1;
    var visibleItems = [];

    function posicionarPortal() {
      if (!wrapper.classList.contains('open')) return;
      var rect = trigger.getBoundingClientRect();
      var vw = window.innerWidth;
      var vh = window.innerHeight;
      var margin = 12;

      var width = Math.min(Math.max(rect.width, 300), vw - margin * 2);
      var left = Math.min(Math.max(margin, rect.left), Math.max(margin, vw - width - margin));

      var spaceBelow = vh - rect.bottom - margin;
      var spaceAbove = rect.top - margin;
      var abrirArriba = spaceBelow < 270 && spaceAbove > spaceBelow;
      var espacio = abrirArriba ? spaceAbove : spaceBelow;
      var chrome = permiteCrearProveedor ? 114 : 68;
      var maxLista = Math.max(140, Math.min(280, espacio - chrome));

      dropdown.style.width = width + 'px';
      dropdown.style.left = left + 'px';
      optionsList.style.maxHeight = maxLista + 'px';

      if (abrirArriba) {
        dropdown.style.top = 'auto';
        dropdown.style.bottom = (vh - rect.top + 6) + 'px';
      } else {
        dropdown.style.bottom = 'auto';
        dropdown.style.top = (rect.bottom + 6) + 'px';
      }
    }

    function sincronizarEtiqueta() {
      trigger.disabled = Boolean(selectEl.disabled);
      var opt = selectEl.options[selectEl.selectedIndex];
      var text = opt ? opt.textContent : '';
      labelSpan.textContent = text || 'Seleccionar...';
      if (!opt || !opt.value) {
        labelSpan.classList.add('is-placeholder');
      } else {
        labelSpan.classList.remove('is-placeholder');
      }
    }

    function renderizarOpciones(filtro) {
      var q = normalizarTexto(filtro);
      while (optionsList.firstChild) {
        optionsList.removeChild(optionsList.firstChild);
      }
      visibleItems = [];
      highlightedIdx = -1;

      Array.prototype.forEach.call(selectEl.options, function (opt) {
        if (opt.hidden) return;
        var label = opt.textContent || '';
        if (q && normalizarTexto(label).indexOf(q) === -1) return;

        var li = document.createElement('li');
        li.className = 'fl-ss-option';
        if (opt.value === selectEl.value) {
          li.classList.add('selected');
        }
        li.setAttribute('role', 'option');
        li.textContent = label;
        li.addEventListener('mousedown', function (ev) {
          ev.preventDefault();
          seleccionarValor(opt.value);
        });
        optionsList.appendChild(li);
        visibleItems.push({ li: li, value: opt.value });
      });

      countSpan.textContent =
        visibleItems.length + (visibleItems.length === 1 ? ' opción' : ' opciones');

      if (visibleItems.length === 0) {
        var emptyLi = document.createElement('li');
        emptyLi.className = 'fl-ss-empty';
        emptyLi.textContent = 'Sin coincidencias para "' + filtro + '"';
        optionsList.appendChild(emptyLi);
      }

      if (createBtn) {
        var limpio = String(filtro || '').trim();
        createBtn.textContent = limpio
          ? '+ Crear proveedor "' + limpio + '"'
          : '+ Crear nuevo proveedor';
      }

      posicionarPortal();
    }

    function seleccionarValor(valor) {
      var cambio = selectEl.value !== valor;
      selectEl.value = valor;
      sincronizarEtiqueta();
      cerrarDropdown();
      if (cambio) {
        selectEl.dispatchEvent(new Event('change', { bubbles: true }));
      }
      trigger.focus();
    }

    function cerrarDropdown() {
      wrapper.classList.remove('open');
      dropdown.classList.remove('open');
      trigger.setAttribute('aria-expanded', 'false');
      if (instanciaAbierta === cerrarDropdown) {
        instanciaAbierta = null;
      }
    }

    function abrirDropdown() {
      if (selectEl.disabled) return;
      if (instanciaAbierta && instanciaAbierta !== cerrarDropdown) {
        instanciaAbierta();
      }
      instanciaAbierta = cerrarDropdown;
      wrapper.classList.add('open');
      dropdown.classList.add('open');
      trigger.setAttribute('aria-expanded', 'true');
      searchInput.value = '';
      renderizarOpciones('');
      posicionarPortal();
      setTimeout(function () {
        searchInput.focus();
      }, 15);
    }

    function actualizarResaltado(nuevoIdx) {
      if (visibleItems.length === 0) return;
      if (nuevoIdx < 0) nuevoIdx = visibleItems.length - 1;
      if (nuevoIdx >= visibleItems.length) nuevoIdx = 0;
      visibleItems.forEach(function (item, idx) {
        item.li.classList.toggle('active', idx === nuevoIdx);
      });
      highlightedIdx = nuevoIdx;
      visibleItems[nuevoIdx].li.scrollIntoView({ block: 'nearest' });
    }

    trigger.addEventListener('click', function () {
      if (wrapper.classList.contains('open')) {
        cerrarDropdown();
      } else {
        abrirDropdown();
      }
    });

    searchInput.addEventListener('input', function () {
      renderizarOpciones(searchInput.value);
    });

    searchInput.addEventListener('keydown', function (ev) {
      if (ev.key === 'ArrowDown') {
        ev.preventDefault();
        actualizarResaltado(highlightedIdx + 1);
      } else if (ev.key === 'ArrowUp') {
        ev.preventDefault();
        actualizarResaltado(highlightedIdx - 1);
      } else if (ev.key === 'Enter') {
        ev.preventDefault();
        if (highlightedIdx >= 0 && visibleItems[highlightedIdx]) {
          seleccionarValor(visibleItems[highlightedIdx].value);
        } else if (visibleItems.length === 1) {
          seleccionarValor(visibleItems[0].value);
        }
      } else if (ev.key === 'Escape') {
        ev.preventDefault();
        cerrarDropdown();
        trigger.focus();
      }
    });

    document.addEventListener('mousedown', function (ev) {
      if (
        wrapper.classList.contains('open') &&
        !wrapper.contains(ev.target) &&
        !dropdown.contains(ev.target)
      ) {
        cerrarDropdown();
      }
    });

    window.addEventListener('resize', posicionarPortal);
    window.addEventListener('scroll', posicionarPortal, true);

    selectEl.addEventListener('change', sincronizarEtiqueta);
    selectEl.addEventListener('fl:refresh-select', function () {
      sincronizarEtiqueta();
      if (wrapper.classList.contains('open')) {
        renderizarOpciones(searchInput.value);
      }
    });

    var obs = new MutationObserver(function () {
      sincronizarEtiqueta();
    });
    obs.observe(selectEl, { childList: true, attributes: true, attributeFilter: ['disabled'] });

    sincronizarEtiqueta();
  }

  function inicializarTodos(root) {
    var contenedor = root || document;
    var selects = contenedor.querySelectorAll('select.form-select');
    Array.prototype.forEach.call(selects, mejorarSelect);
  }

  window.FluitronicSearchSelect = {
    init: inicializarTodos,
    enhance: mejorarSelect
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function () { inicializarTodos(document); });
  } else {
    inicializarTodos(document);
  }

  var domObserver = new MutationObserver(function (mutations) {
    mutations.forEach(function (m) {
      m.addedNodes.forEach(function (node) {
        if (node.nodeType === 1) {
          if (node.matches && node.matches('select.form-select')) {
            mejorarSelect(node);
          } else if (node.querySelectorAll) {
            inicializarTodos(node);
          }
        }
      });
    });
  });

  if (document.body) {
    domObserver.observe(document.body, { childList: true, subtree: true });
  }
})();
