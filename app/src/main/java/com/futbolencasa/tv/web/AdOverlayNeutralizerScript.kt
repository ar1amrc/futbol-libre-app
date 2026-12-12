package com.futbolencasa.tv.web

object AdOverlayNeutralizerScript {

    val INSTALL_NEUTRALIZER_JS: String = """
        (function() {
            try {
                var adHrefPattern = /(invoke_layer|trvid=|\/jump\/next\.php|scrwidth=|q3yj0q0s)/i;
                var cornerPopupTextPattern = /(1\s+new\s+message|new\s+message|mensaje\s+nuevo|skip\s+ad|cerrar\s+anuncio|quitar\s+publicidad)/i;

                if (!window.__fecOpenPatched && typeof window.open === 'function') {
                    window.__fecOpenPatched = true;
                    var originalOpen = window.open;
                    window.open = function(url, target, features) {
                        try {
                            if (typeof url === 'string' && adHrefPattern.test(url)) {
                                return null;
                            }
                        } catch (e) {}
                        return originalOpen.apply(window, arguments);
                    };
                }

                function hasLargePlayerIframe(el) {
                    var iframes = el.querySelectorAll('iframe');
                    for (var k = 0; k < iframes.length; k++) {
                        var ir = iframes[k].getBoundingClientRect();
                        if (ir.width >= 300 && ir.height >= 180) {
                            return true;
                        }
                    }
                    return false;
                }

                function neutralizeElement(el) {
                    el.dataset.fecShieldRemoved = '1';
                    el.style.setProperty('pointer-events', 'none', 'important');
                    el.style.setProperty('display', 'none', 'important');
                }

                function scanAndNeutralize() {
                    var vw = window.innerWidth || 1920;
                    var vh = window.innerHeight || 1080;
                    var nodes = document.querySelectorAll('div, a, section, aside, span');
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        if (!el || el.id === 'fec-fs-trigger' || el.dataset.fecShieldRemoved === '1') {
                            continue;
                        }
                        if (el === document.body || el === document.documentElement) {
                            continue;
                        }
                        var cs = window.getComputedStyle(el);
                        if (cs.display === 'none' || cs.visibility === 'hidden' || cs.pointerEvents === 'none') {
                            continue;
                        }
                        var pos = cs.position;
                        if (pos !== 'fixed' && pos !== 'absolute') {
                            continue;
                        }
                        var r = el.getBoundingClientRect();
                        var z = parseInt(cs.zIndex, 10);
                        var zNum = isNaN(z) ? 0 : z;

                        if (pos === 'fixed' && zNum >= 9999 && !el.querySelector('video, audio') && !hasLargePlayerIframe(el)) {
                            var hasAdBlankAnchor = false;
                            if (el.tagName === 'A' &&
                                (el.getAttribute('target') || '').toLowerCase() === '_blank' &&
                                adHrefPattern.test(el.getAttribute('href') || '')
                            ) {
                                hasAdBlankAnchor = true;
                            } else {
                                var blankLinks = el.querySelectorAll('a[target="_blank"]');
                                for (var b = 0; b < blankLinks.length; b++) {
                                    if (adHrefPattern.test(blankLinks[b].getAttribute('href') || '')) {
                                        hasAdBlankAnchor = true;
                                        break;
                                    }
                                }
                            }
                            if (hasAdBlankAnchor) {
                                neutralizeElement(el);
                                continue;
                            }
                            var cardText = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                            if (zNum >= 99999 &&
                                r.width > 0 && r.height > 0 &&
                                r.width <= vw * 0.55 && r.height <= vh * 0.45 &&
                                cornerPopupTextPattern.test(cardText)
                            ) {
                                neutralizeElement(el);
                                continue;
                            }
                        }

                        if (r.width < vw * 0.45 || r.height < vh * 0.45) {
                            continue;
                        }
                        if (el.querySelector('video, iframe, audio, input, form, button, select')) {
                            continue;
                        }
                        var txt = (el.innerText || el.textContent || '').replace(/\s+/g, '').trim();
                        if (txt.length > 0) {
                            continue;
                        }
                        var isBlankTargetLink = el.tagName === 'A' &&
                            ((el.getAttribute('target') || '').toLowerCase() === '_blank');
                        var isTransparent = (parseFloat(cs.opacity) < 0.25) ||
                            cs.backgroundColor === 'rgba(0, 0, 0, 0)' ||
                            cs.backgroundColor === 'transparent';
                        if (isBlankTargetLink || (zNum >= 100 && isTransparent)) {
                            neutralizeElement(el);
                        }
                    }
                }

                scanAndNeutralize();

                if (!window.__fecAdNeutralizerInstalled && document.documentElement && typeof MutationObserver !== 'undefined') {
                    window.__fecAdNeutralizerInstalled = true;
                    var pendingTimer = null;
                    var observer = new MutationObserver(function() {
                        if (pendingTimer) {
                            return;
                        }
                        pendingTimer = setTimeout(function() {
                            pendingTimer = null;
                            scanAndNeutralize();
                        }, 180);
                    });
                    observer.observe(document.documentElement, { childList: true, subtree: true });
                }
                return 'NEUTRALIZED';
            } catch (e) {
                return 'ERR';
            }
        })();
    """.trimIndent()
}
