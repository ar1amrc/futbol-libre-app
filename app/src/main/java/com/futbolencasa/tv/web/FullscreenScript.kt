package com.futbolencasa.tv.web

object FullscreenScript {

    val REQUEST_FULLSCREEN_JS: String = """
        (function() {
            if (document.fullscreenElement || document.webkitFullscreenElement) {
                return 'ALREADY_FULLSCREEN';
            }

            function findLargest(elements, minW, minH) {
                var best = null;
                var bestArea = 0;
                for (var i = 0; i < elements.length; i++) {
                    var el = elements[i];
                    var r = el.getBoundingClientRect();
                    if (r.width >= minW && r.height >= minH && r.bottom > 0 && r.right > 0) {
                        var area = r.width * r.height;
                        if (area > bestArea) {
                            bestArea = area;
                            best = el;
                        }
                    }
                }
                return best;
            }

            var target = findLargest(document.querySelectorAll('video'), 200, 120);
            if (!target) {
                target = findLargest(document.querySelectorAll('iframe'), 240, 140);
            }
            if (!target) {
                return 'NOT_FOUND';
            }

            if (target.tagName === 'IFRAME') {
                var tr = target.getBoundingClientRect();
                var vw = window.innerWidth || 1920;
                var vh = window.innerHeight || 1080;
                if (tr.width >= vw * 0.92 && tr.height >= vh * 0.92) {
                    return 'ALREADY_FULLSCREEN';
                }
                target.setAttribute('allowfullscreen', 'true');
                var allowAttr = target.getAttribute('allow') || '';
                if (allowAttr.indexOf('fullscreen') === -1) {
                    target.setAttribute('allow', (allowAttr ? allowAttr + '; ' : '') + 'fullscreen *');
                }
            }

            var existing = document.getElementById('fec-fs-trigger');
            if (existing && existing.parentNode) {
                existing.parentNode.removeChild(existing);
            }

            var btn = document.createElement('button');
            btn.id = 'fec-fs-trigger';
            btn.type = 'button';
            btn.setAttribute('aria-hidden', 'true');
            btn.style.cssText = 'position:fixed;top:0;left:0;width:4px;height:4px;opacity:0.001;z-index:2147483647;border:0;padding:0;margin:0;background:transparent;';

            function cleanup() {
                if (btn.parentNode) {
                    btn.parentNode.removeChild(btn);
                }
            }

            btn.addEventListener('click', function(ev) {
                ev.stopPropagation();
                ev.preventDefault();
                cleanup();
                try {
                    if (!window.__fecSavedScroll) {
                        window.__fecSavedScroll = {
                            x: window.scrollX || window.pageXOffset || 0,
                            y: window.scrollY || window.pageYOffset || 0
                        };
                    }
                    if (document.documentElement) {
                        document.documentElement.style.setProperty('scroll-behavior', 'auto', 'important');
                        document.documentElement.scrollTop = 0;
                    }
                    if (document.body) document.body.scrollTop = 0;
                    try {
                        window.scrollTo({ left: 0, top: 0, behavior: 'instant' });
                    } catch (e) {
                        window.scrollTo(0, 0);
                    }
                    var fn = target.requestFullscreen || target.webkitRequestFullscreen;
                    if (fn) {
                        var p = fn.call(target);
                        if (p && typeof p.catch === 'function') {
                            p.catch(function() {});
                        }
                    }
                } catch (e) {}
            }, { once: true });

            var root = document.body || document.documentElement;
            if (!root) {
                return 'NOT_FOUND';
            }
            root.appendChild(btn);
            setTimeout(cleanup, 1500);
            return 'ARMED';
        })();
    """.trimIndent()

    val RESET_SCROLL_FOR_FULLSCREEN_JS: String = """
        (function() {
            try {
                if (!window.__fecSavedScroll) {
                    window.__fecSavedScroll = {
                        x: window.scrollX || window.pageXOffset || 0,
                        y: window.scrollY || window.pageYOffset || 0
                    };
                }
                if (!window.__fecSavedContainers) {
                    var savedContainers = [];
                    var containers = document.querySelectorAll('div, main, section');
                    for (var i = 0; i < containers.length; i++) {
                        var el = containers[i];
                        if (el && (el.scrollTop > 0 || el.scrollLeft > 0)) {
                            savedContainers.push({
                                el: el,
                                top: el.scrollTop,
                                left: el.scrollLeft
                            });
                            el.scrollTop = 0;
                            el.scrollLeft = 0;
                        }
                    }
                    window.__fecSavedContainers = savedContainers;
                } else {
                    for (var j = 0; j < window.__fecSavedContainers.length; j++) {
                        var item = window.__fecSavedContainers[j];
                        if (item && item.el) {
                            item.el.scrollTop = 0;
                            item.el.scrollLeft = 0;
                        }
                    }
                }
                if (document.documentElement) {
                    document.documentElement.style.setProperty('scroll-behavior', 'auto', 'important');
                    document.documentElement.scrollTop = 0;
                }
                if (document.body) document.body.scrollTop = 0;
                try {
                    window.scrollTo({ left: 0, top: 0, behavior: 'instant' });
                } catch (e) {
                    window.scrollTo(0, 0);
                }
            } catch (e) {}
        })();
    """.trimIndent()

    val RESTORE_SCROLL_AFTER_FULLSCREEN_JS: String = """
        (function() {
            try {
                var savedContainers = window.__fecSavedContainers;
                window.__fecSavedContainers = null;
                if (savedContainers && savedContainers.length) {
                    for (var i = 0; i < savedContainers.length; i++) {
                        var item = savedContainers[i];
                        if (item && item.el) {
                            item.el.scrollTop = item.top;
                            item.el.scrollLeft = item.left;
                        }
                    }
                }
                var saved = window.__fecSavedScroll;
                window.__fecSavedScroll = null;
                if (saved && (saved.x > 0 || saved.y > 0)) {
                    window.scrollTo(saved.x, saved.y);
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
