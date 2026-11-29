import { createHash, randomBytes, timingSafeEqual } from "node:crypto";
import { createServer } from "node:http";
import { pathToFileURL } from "node:url";
import { googlePhotos } from "./google-photos.mjs";

const sessionLifetime = 10 * 60_000;
const photoRetryInterval = 3_000;
const maxSessions = 32;
const random = () => randomBytes(32).toString("base64url");

export function wallpaperServer({ origin, photos, now = Date.now }) {
    const sessions = new Map();

    function dispose(session) {
        if (!sessions.delete(session.id)) return;
        clearTimeout(session.timer);
        if (session.token && session.pickerId) {
            void photos.remove(session.token, session.pickerId).catch(() => {});
        }
    }

    function get(id) {
        const session = sessions.get(id);
        if (session && session.expires <= now()) dispose(session);
        return sessions.get(id);
    }

    async function poll(session) {
        if (session.phase !== "selecting" || session.inFlight) return;
        if (now() >= session.pollDeadline) {
            session.phase = "expired";
            return;
        }
        if (now() < session.nextPoll) return;
        session.inFlight = true;
        try {
            const result = await photos.status(session.token, session.pickerId);
            if (result.mediaItemsSet) {
                session.image = await photos.image(session.token, session.pickerId);
                session.phase = session.image ? "ready" : "no-photo";
            } else {
                session.nextPoll = now() + seconds(result.pollingConfig?.pollInterval, session.pollInterval);
            }
        } catch {
            session.phase = "failed";
        } finally {
            session.inFlight = false;
        }
    }

    async function handle(req, res) {
        const url = new URL(req.url, origin);
        if (req.method === "POST" && url.pathname === "/v1/wallpapers") {
            if (sessions.size >= maxSessions) return json(res, 429, { error: "Try again later." });
            const session = {
                id: random(), tvToken: random(), verifier: random(), state: random(),
                phase: "authorize", expires: now() + sessionLifetime,
            };
            session.timer = setTimeout(() => dispose(session), sessionLifetime).unref();
            sessions.set(session.id, session);
            return json(res, 201, {
                id: session.id, token: session.tvToken,
                authorizationUrl: `${origin}/authorize/${session.id}`,
                expiresInSeconds: sessionLifetime / 1000,
            });
        }

        const authorize = url.pathname.match(/^\/authorize\/([\w-]{43})$/);
        if (req.method === "GET" && authorize) {
            const session = get(authorize[1]);
            if (!session) return message(res, 404, "Start a new wallpaper session on the TV.");
            if (session.phase === "selecting") return redirect(res, session.pickerUri);
            if (session.phase !== "authorize") return message(res, 409, "Return to the TV to continue.");
            const challenge = createHash("sha256").update(session.verifier).digest("base64url");
            return redirect(res, photos.authorize(session.state, challenge));
        }

        if (req.method === "GET" && url.pathname === "/oauth/callback") {
            const state = url.searchParams.get("state");
            const session = state && [...sessions.values()].find((item) => item.state === state);
            if (!session || !get(session.id) || session.phase !== "authorize") {
                return message(res, 400, "This authorization session has expired.");
            }
            session.state = null;
            const code = url.searchParams.get("code");
            if (!code || url.searchParams.has("error")) {
                session.phase = "cancelled";
                return message(res, 400, "Google authorization was cancelled.");
            }
            session.phase = "connecting";
            try {
                session.token = await photos.token(code, session.verifier);
                if (!session.token) throw new Error("Missing Google access token");
                const picker = await photos.create(session.token);
                if (!get(session.id)) {
                    await photos.remove(session.token, picker.id).catch(() => {});
                    return message(res, 400, "This authorization session has expired.");
                }
                session.pickerId = picker.id;
                session.pickerUri = picker.pickerUri;
                session.pollInterval = seconds(picker.pollingConfig?.pollInterval, photoRetryInterval);
                session.pollDeadline = Math.min(
                    session.expires,
                    now() + seconds(picker.pollingConfig?.timeoutIn, sessionLifetime, 0),
                    Date.parse(picker.expireTime) || session.expires,
                );
                session.nextPoll = now() + session.pollInterval;
                session.phase = "selecting";
                return redirect(res, session.pickerUri);
            } catch {
                session.phase = "failed";
                return message(res, 502, "Google Photos could not start. Return to your TV to retry.");
            }
        }

        const path = url.pathname.match(/^\/v1\/wallpapers\/([\w-]{43})(\/photo)?$/);
        const session = path && get(path[1]);
        if (!session || !matches(req.headers.authorization, session.tvToken)) {
            return json(res, 404, { error: "Wallpaper session unavailable." });
        }
        if (req.method === "DELETE" && !path[2]) {
            dispose(session);
            return res.writeHead(204).end();
        }
        if (req.method === "GET" && path[2]) {
            if (session.phase !== "ready") return json(res, 409, { error: "Photo is not ready." });
            return send(res, 200, session.image.type, session.image.data);
        }
        if (req.method === "GET" && !path[2]) {
            await poll(session);
            if (!get(session.id)) return json(res, 404, { error: "Wallpaper session unavailable." });
            return json(res, 200, { phase: session.phase, pollAfterMs: photoRetryInterval });
        }
        return json(res, 405, { error: "Method is unavailable." });
    }

    const server = createServer({ headersTimeout: 10_000, requestTimeout: 20_000 }, (req, res) => {
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("X-Content-Type-Options", "nosniff");
        req.resume();
        handle(req, res).catch(() => {
            if (!res.headersSent) json(res, 500, { error: "Wallpaper service error." });
            else res.destroy();
        });
    });
    server.on("close", () => {
        for (const session of sessions.values()) dispose(session);
    });
    return server;
}

function seconds(value, fallback, minimum = 1000) {
    if (typeof value !== "string" || !/^\d+(\.\d+)?s$/.test(value)) return fallback;
    return Math.max(minimum, Math.ceil(Number(value.slice(0, -1)) * 1000));
}

function matches(header, token) {
    if (typeof header !== "string") return false;
    const expected = Buffer.from(`Bearer ${token}`);
    const actual = Buffer.from(header);
    return expected.byteLength === actual.byteLength && timingSafeEqual(expected, actual);
}

function send(res, status, type, body) {
    res.writeHead(status, { "Content-Type": type, "Content-Length": Buffer.byteLength(body) }).end(body);
}

const json = (res, status, body) => send(res, status, "application/json", JSON.stringify(body));
const message = (res, status, body) => send(res, status, "text/plain; charset=utf-8", body);
const redirect = (res, location) => res.writeHead(303, { Location: location }).end();

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
    const { TEZVIZARD_PHOTOS_ORIGIN, GOOGLE_PHOTOS_CLIENT_ID, GOOGLE_PHOTOS_CLIENT_SECRET } = process.env;
    const origin = TEZVIZARD_PHOTOS_ORIGIN && new URL(TEZVIZARD_PHOTOS_ORIGIN);
    if (!origin || origin.protocol !== "https:" || origin.origin !== TEZVIZARD_PHOTOS_ORIGIN
        || !GOOGLE_PHOTOS_CLIENT_ID || !GOOGLE_PHOTOS_CLIENT_SECRET) {
        throw new Error("Set the public HTTPS origin and Google web OAuth credentials first.");
    }
    const photos = googlePhotos({
        clientId: GOOGLE_PHOTOS_CLIENT_ID, clientSecret: GOOGLE_PHOTOS_CLIENT_SECRET,
        redirectUri: `${origin.origin}/oauth/callback`,
    });
    const port = Number(process.env.PORT || 8787);
    const host = process.env.HOST || "127.0.0.1";
    wallpaperServer({ origin: origin.origin, photos }).listen(port, host, () => {
        console.log(`TezVizard wallpaper service listening on ${host}:${port}`);
    });
}
