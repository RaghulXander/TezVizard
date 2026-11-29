const picker = "https://photospicker.googleapis.com/v1";
const scope = "https://www.googleapis.com/auth/photospicker.mediaitems.readonly";
const maxImageBytes = 5 * 1024 * 1024;
const imageTypes = new Set(["image/jpeg", "image/png", "image/webp"]);

export function googlePhotos({ clientId, clientSecret, redirectUri }) {
    const authorized = (url, token, options = {}) => request(url, {
        ...options,
        headers: { ...options.headers, Authorization: `Bearer ${token}` },
    });
    return {
        authorize(state, challenge) {
            const url = new URL("https://accounts.google.com/o/oauth2/v2/auth");
            url.search = new URLSearchParams({
                client_id: clientId, redirect_uri: redirectUri, response_type: "code",
                scope, state, code_challenge: challenge, code_challenge_method: "S256",
                access_type: "online",
            });
            return url.href;
        },
        async token(code, verifier) {
            const response = await request("https://oauth2.googleapis.com/token", {
                method: "POST",
                body: new URLSearchParams({
                    client_id: clientId, client_secret: clientSecret, redirect_uri: redirectUri,
                    grant_type: "authorization_code", code, code_verifier: verifier,
                }),
            });
            return (await response.json()).access_token;
        },
        async create(token) {
            const response = await authorized(`${picker}/sessions`, token, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ pickingConfig: { maxItemCount: "1" } }),
            });
            const session = await response.json();
            const url = new URL(session.pickerUri);
            if (url.origin !== "https://photos.google.com") throw new Error("Unexpected picker origin");
            return { ...session, pickerUri: url.href };
        },
        async status(token, id) {
            return (await authorized(`${picker}/sessions/${encodeURIComponent(id)}`, token)).json();
        },
        async image(token, id) {
            const url = new URL(`${picker}/mediaItems`);
            url.searchParams.set("sessionId", id);
            const response = await authorized(url, token);
            const { mediaItems } = await response.json();
            const item = mediaItems?.find((entry) => entry.type === "PHOTO");
            if (!item) return null;

            const base = new URL(item.mediaFile.baseUrl);
            if (base.protocol !== "https:" || !/^lh\d+\.googleusercontent\.com$/.test(base.hostname)
                || base.port || base.username || base.password || base.search || base.hash) {
                throw new Error("Unexpected Google Photos image origin");
            }
            const content = await authorized(`${base.href}=w1920-h1080`, token);
            const type = content.headers.get("content-type")?.split(";")[0];
            if (!imageTypes.has(type) || Number(content.headers.get("content-length")) > maxImageBytes) {
                await content.body.cancel();
                throw new Error("Unsupported or oversized photo");
            }
            const blocks = [];
            let bytes = 0;
            const reader = content.body.getReader();
            try {
                for (;;) {
                    const { done, value } = await reader.read();
                    if (done) break;
                    bytes += value.byteLength;
                    if (bytes > maxImageBytes) throw new Error("Photo is too large");
                    blocks.push(value);
                }
            } finally {
                await reader.cancel();
            }
            if (!bytes) throw new Error("Empty photo");
            return { type, data: Buffer.concat(blocks, bytes) };
        },
        async remove(token, id) {
            await authorized(`${picker}/sessions/${encodeURIComponent(id)}`, token, { method: "DELETE" });
        },
    };
}

async function request(url, options) {
    const response = await fetch(url, {
        ...options, redirect: "error", signal: AbortSignal.timeout(15_000),
    });
    if (!response.ok) {
        await response.body?.cancel();
        throw new Error(`Google request failed: ${response.status}`);
    }
    return response;
}
