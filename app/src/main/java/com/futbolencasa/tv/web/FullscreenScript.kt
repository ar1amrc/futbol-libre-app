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
}
