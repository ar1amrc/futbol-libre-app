package com.futbolencasa.tv.web

object TvLayoutStyleScript {

    val APPLY_TV_LAYOUT_FIX_JS: String = """
        (function() {
            try {
                if (document.fullscreenElement || document.webkitFullscreenElement) {
                    return 'FULLSCREEN';
                }

                var root = document.body || document.documentElement;
                if (!root) {
                    return 'NO_ROOT';
                }

                function rectsOverlap(a, b) {
                    if (!a || !b || a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0) {
                        return false;
                    }
                    return !(a.right <= b.left + 1 ||
                        a.left >= b.right - 1 ||
                        a.bottom <= b.top + 1 ||
                        a.top >= b.bottom - 1);
                }

                var unfixedHeaderHeight = 0;
                var headerNodes = document.querySelectorAll('header, nav, [role="banner"]');
                var headerRects = [];
                for (var i = 0; i < headerNodes.length; i++) {
                    var h = headerNodes[i];
                    var hs = window.getComputedStyle(h);
                    var hr = h.getBoundingClientRect();
                    if (hr.width >= window.innerWidth * 0.45 && hr.height >= 24 && hr.height <= 150) {
                        if ((hs.position === 'fixed' || hs.position === 'sticky') && hr.top <= 20) {
                            h.style.setProperty('position', 'static', 'important');
                            h.style.setProperty('top', 'auto', 'important');
                            h.style.setProperty('left', 'auto', 'important');
                            h.style.setProperty('right', 'auto', 'important');
                            h.style.setProperty('transform', 'none', 'important');
                            h.style.setProperty('z-index', '1', 'important');
                            if (hr.height > unfixedHeaderHeight) {
                                unfixedHeaderHeight = hr.height;
                            }
                        }
                        headerRects.push(h.getBoundingClientRect());
                    }
                }

                if (unfixedHeaderHeight > 0 && document.body) {
                    var bodyPaddingTop = parseFloat(window.getComputedStyle(document.body).paddingTop) || 0;
                    if (bodyPaddingTop >= 36 && bodyPaddingTop <= unfixedHeaderHeight + 36) {
                        document.body.style.setProperty('padding-top', '0px', 'important');
                    }
                }

                function normalizeFlowBox(el, extraMarginBottom) {
                    var cs = window.getComputedStyle(el);
                    var mt = parseFloat(cs.marginTop) || 0;
                    var mb = parseFloat(cs.marginBottom) || 0;
                    var topVal = cs.top;
                    var isOutOfFlow = cs.position === 'fixed' || cs.position === 'absolute' || cs.position === 'sticky';
                    var hasNegativeMargin = mt < 0 || mb < 0;
                    var hasTopOffset = topVal && topVal !== 'auto' && topVal !== '0px';
                    var hasTransform = cs.transform && cs.transform !== 'none';

                    if (isOutOfFlow || hasNegativeMargin || hasTopOffset || hasTransform) {
                        if (isOutOfFlow || hasTopOffset) {
                            el.style.setProperty('position', 'relative', 'important');
                            el.style.setProperty('top', 'auto', 'important');
                            el.style.setProperty('bottom', 'auto', 'important');
                            el.style.setProperty('left', 'auto', 'important');
                            el.style.setProperty('right', 'auto', 'important');
                        }
                        if (mt < 0) {
                            el.style.setProperty('margin-top', '6px', 'important');
                        }
                        if (mb < extraMarginBottom) {
                            el.style.setProperty('margin-bottom', extraMarginBottom + 'px', 'important');
                        }
                        if (hasTransform) {
                            el.style.setProperty('transform', 'none', 'important');
                        }
                    }
                }

                var actionSelector = 'button, a, [role="button"]';
                var candidates = document.querySelectorAll(actionSelector);
                var fixedAny = false;

                for (var j = 0; j < candidates.length; j++) {
                    var btn = candidates[j];
                    var txt = (btn.innerText || btn.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (txt.indexOf('bloquear anuncios') === -1 && txt.indexOf('pantalla completa') === -1) {
                        continue;
                    }

                    var container = btn;
                    while (container.parentElement &&
                        container.parentElement !== document.body &&
                        container.parentElement !== document.documentElement) {
                        var parent = container.parentElement;
                        if (parent.querySelector('video, iframe')) {
                            break;
                        }
                        var pr = parent.getBoundingClientRect();
                        if (pr.height > 170) {
                            break;
                        }
                        container = parent;
                    }

                    var cr = container.getBoundingClientRect();
                    var containerStyle = window.getComputedStyle(container);
                    var overlapsHeader = false;
                    for (var k = 0; k < headerRects.length; k++) {
                        if (rectsOverlap(cr, headerRects[k])) {
                            overlapsHeader = true;
                            break;
                        }
                    }
                    var negativeMargin = (parseFloat(containerStyle.marginTop) || 0) < 0;
                    var positioned = containerStyle.position === 'fixed' || containerStyle.position === 'absolute';

                    var node = btn;
                    while (node && node !== document.body) {
                        normalizeFlowBox(node, 6);
                        if (node === container) {
                            break;
                        }
                        node = node.parentElement;
                    }

                    if (overlapsHeader || negativeMargin || positioned) {
                        container.style.setProperty('position', 'relative', 'important');
                        container.style.setProperty('top', 'auto', 'important');
                        container.style.setProperty('left', 'auto', 'important');
                        container.style.setProperty('margin-top', '10px', 'important');
                        container.style.setProperty('margin-bottom', '10px', 'important');
                        container.style.setProperty('transform', 'none', 'important');
                        container.style.setProperty('z-index', '2', 'important');
                        container.style.setProperty('clear', 'both', 'important');
                        fixedAny = true;
                    }
                }

                var textNodes = document.querySelectorAll('p, div, span, small');
                for (var t = 0; t < textNodes.length; t++) {
                    var tn = textNodes[t];
                    if (tn.querySelector('video, iframe')) {
                        continue;
                    }
                    var tText = (tn.innerText || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (tText.indexOf('inicia el v') === 0 && tText.indexOf('bloquear anuncios') !== -1 && tText.length < 120) {
                        normalizeFlowBox(tn, 8);
                        tn.style.setProperty('position', 'relative', 'important');
                        tn.style.setProperty('z-index', '2', 'important');
                    }
                }

                return fixedAny ? 'FIXED' : 'SCANNED';
            } catch (e) {
                return 'ERR';
            }
        })();
    """.trimIndent()
}
