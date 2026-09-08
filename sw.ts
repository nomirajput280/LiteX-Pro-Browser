const CACHE = "litex-shell-v1";
self.addEventListener("install", (event: any) => {
  event.waitUntil(caches.open(CACHE).then(c => c.addAll(["/"])));
});
self.addEventListener("fetch", (event: any) => {
  if (event.request.method === "GET") {
    event.respondWith(caches.match(event.request).then((cached) => cached || fetch(event.request)));
  }
});
