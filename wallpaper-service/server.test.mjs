import assert from "node:assert/strict";
import { once } from "node:events";
import { test } from "node:test";
import { wallpaperServer } from "./server.mjs";

const origin = "https://wallpaper.example";
const png = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aWU0AAAAASUVORK5CYII=", "base64");

async function fixture(t) {
    let now = 0;
    const events = [];
    const photos = {
        authorize(state, challenge) {
            assert.match(challenge, /^[a-zA-Z0-9_-]{43}$/);
            return `https://accounts.google.com/?state=${state}`;
        },
        async token(code, verifier) {
            assert.equal(code, "accepted");
            assert.match(verifier, /^[a-zA-Z0-9_-]{43}$/);
            events.push("token");
            return "fake-google-token";
        },
        async create() {
            return {
                id: "picker-session",
                pickerUri: "https://photos.google.com/pick",
                pollingConfig: { pollInterval: "2s", timeoutIn: "60s" },
            };
        },
        async status() {
            events.push("status");
            return { mediaItemsSet: true };
        },
        async image() {
            return { data: png, type: "image/png" };
        },
        async remove() {
            events.push("removed");
        },
    };
    const server = wallpaperServer({ origin, photos, now: () => now });
    server.listen(0, "127.0.0.1");
    await once(server, "listening");
    t.after(() => server.close());
    const request = (path, options = {}) => fetch(`http://127.0.0.1:${server.address().port}${path}`, {
        ...options, redirect: "manual",
    });
    const response = await request("/v1/wallpapers", { method: "POST" });
    assert.equal(response.status, 201);
    const session = await response.json();
    const path = `/v1/wallpapers/${session.id}`;
    const auth = { Authorization: `Bearer ${session.token}` };
    const browserResponse = await request(new URL(session.authorizationUrl).pathname);
    const state = new URL(browserResponse.headers.get("location")).searchParams.get("state");
    return { request, path, state, auth, events, advance: (ms) => { now += ms; } };
}

test("separates phone authorization from TV access and delivers the chosen image", async (t) => {
    const { request, path, state, auth, events, advance } = await fixture(t);
    assert.equal((await request(path)).status, 404);
    assert.equal((await request(`${path}/photo`, { headers: auth })).status, 409);
    assert.equal((await request("/oauth/callback?state=wrong&code=accepted")).status, 400);

    const callback = `/oauth/callback?state=${state}&code=accepted`;
    const authorized = await request(callback);
    assert.equal(authorized.headers.get("location"), "https://photos.google.com/pick");
    assert.equal((await request(callback)).status, 400);

    assert.equal((await (await request(path, { headers: auth })).json()).phase, "selecting");
    assert.deepEqual(events, ["token"]);
    advance(2_000);
    assert.equal((await (await request(path, { headers: auth })).json()).phase, "ready");
    const image = await request(`${path}/photo`, { headers: auth });
    assert.equal(image.headers.get("content-type"), "image/png");
    assert.deepEqual(Buffer.from(await image.arrayBuffer()), png);

    assert.equal((await request(path, { method: "DELETE", headers: auth })).status, 204);
    assert.equal((await request(path, { headers: auth })).status, 404);
    assert.deepEqual(events, ["token", "status", "removed"]);
});

test("expires stale sessions and stops when Google authorization is declined", async (t) => {
    const { request, path, state, auth, events, advance } = await fixture(t);
    const reply = await request(`/oauth/callback?state=${state}&error=access_denied`);
    assert.equal(reply.status, 400);
    assert.equal((await (await request(path, { headers: auth })).json()).phase, "cancelled");
    advance(601_000);
    assert.equal((await request(path, { headers: auth })).status, 404);
    assert.deepEqual(events, []);
});
