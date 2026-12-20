// Artiin page helper: collects text and comic pictures, and swaps in translations.
// Injected by the app; talks to Kotlin through window.ArtiinBridge.
(function () {
  if (window.__artiin) return;
  var SKIP = { SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, TEXTAREA: 1, CODE: 1, PRE: 1, SVG: 1, INPUT: 1, SELECT: 1, OPTION: 1, IFRAME: 1, CANVAS: 1 };
  var units = [];   // { el or node, original }
  var images = [];  // { img, original src, srcset }
  var showing = 'terjemahan';
  var hasLetter = /\p{L}/u;

  function visibleText(node) {
    for (var p = node.parentElement; p; p = p.parentElement) {
      if (SKIP[p.tagName]) return false;
      if (p.isContentEditable) return false;
    }
    return true;
  }

  // Text nodes not yet sent, in reading order.
  function collectText() {
    var out = [];
    var walker = document.createTreeWalker(document.body || document.documentElement, NodeFilter.SHOW_TEXT);
    var n;
    while ((n = walker.nextNode())) {
      if (n.__artiin !== undefined) continue;
      var t = n.nodeValue;
      if (!t || t.trim().length < 2 || !hasLetter.test(t)) continue;
      if (!visibleText(n)) continue;
      n.__artiin = units.length;
      units.push({ node: n, original: t, translated: null });
      out.push({ i: n.__artiin, t: t });
    }
    return out;
  }

  // Large pictures that look like comic pages or panels, in reading order.
  function collectImages() {
    var out = [];
    var all = document.images;
    for (var k = 0; k < all.length; k++) {
      var img = all[k];
      if (img.dataset.artiin !== undefined) continue;
      var src = img.currentSrc || img.src || img.dataset.src || img.dataset.original || img.getAttribute('data-lazy-src') || '';
      if (!src || src.indexOf('data:') === 0 || src.indexOf('blob:') === 0) continue;
      var w = img.naturalWidth || img.width, h = img.naturalHeight || img.height;
      var shown = img.getBoundingClientRect().width;
      if (w < 300 || h < 200 || shown < 150) continue;
      img.dataset.artiin = String(images.length);
      images.push({ img: img, src: src, srcset: img.getAttribute('srcset'), translated: null });
      out.push({ i: images.length - 1, src: new URL(src, location.href).href });
    }
    return out;
  }

  window.__artiin = {
    text: function () { ArtiinBridge.teks(JSON.stringify(collectText())); },
    images: function () { ArtiinBridge.gambar(JSON.stringify(collectImages())); },
    setText: function (list) {
      for (var k = 0; k < list.length; k++) {
        var u = units[list[k].i];
        if (!u) continue;
        // Keep the original's leading/trailing spaces so words don't run together.
        var lead = u.original.match(/^\s*/)[0], trail = u.original.match(/\s*$/)[0];
        u.translated = lead + list[k].t + trail;
        if (showing === 'terjemahan') u.node.nodeValue = u.translated;
      }
    },
    setImage: function (i, url) {
      var m = images[i];
      if (!m) return;
      m.translated = url;
      if (showing === 'terjemahan') { m.img.removeAttribute('srcset'); m.img.src = url; }
    },
    show: function (mode) {
      showing = mode;
      for (var k = 0; k < units.length; k++) {
        var u = units[k];
        if (u.translated) u.node.nodeValue = mode === 'asli' ? u.original : u.translated;
      }
      for (var j = 0; j < images.length; j++) {
        var m = images[j];
        if (!m.translated) continue;
        if (mode === 'asli') { m.img.src = m.src; if (m.srcset) m.img.setAttribute('srcset', m.srcset); }
        else { m.img.removeAttribute('srcset'); m.img.src = m.translated; }
      }
    },
    sample: function () { return (document.body ? document.body.innerText : '').slice(0, 2000); }
  };
})();
