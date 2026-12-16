export default {
    async fetch(request, env) {
        if (request.method !== "GET" && request.method !== "HEAD") {
            return new Response("Metodo non permesso", { status: 405, headers: { Allow: "GET, HEAD" } });
        }
        const key = decodeURIComponent(new URL(request.url).pathname.slice(1));
        if (!key) {
            return new Response("Non trovato", { status: 404 });
        }

        if (request.method === "HEAD") {
            const object = await env.MAPS.head(key);
            if (object === null) {
                return new Response(null, { status: 404 });
            }
            const headers = baseHeaders(object);
            headers.set("content-length", String(object.size));
            return new Response(null, { headers });
        }

        const object = await env.MAPS.get(key, { range: request.headers, onlyIf: request.headers });
        if (object === null) {
            return new Response("Non trovato", { status: 404 });
        }
        const headers = baseHeaders(object);

        if (!("body" in object)) {
            return new Response(null, { status: 304, headers });
        }

        if (request.headers.has("range") && object.range) {
            const { offset, length } = resolve(object.range, object.size);
            headers.set("content-range", `bytes ${offset}-${offset + length - 1}/${object.size}`);
            headers.set("content-length", String(length));
            return new Response(object.body, { status: 206, headers });
        }
        headers.set("content-length", String(object.size));
        return new Response(object.body, { headers });
    },
};

function baseHeaders(object) {
    const headers = new Headers();
    object.writeHttpMetadata(headers);
    headers.set("etag", object.httpEtag);
    headers.set("accept-ranges", "bytes");
    return headers;
}

function resolve(range, size) {
    if ("suffix" in range) {
        const length = Math.min(range.suffix, size);
        return { offset: size - length, length };
    }
    const offset = range.offset ?? 0;
    const length = range.length ?? size - offset;
    return { offset, length };
}
