"use strict";
// AJAX bằng Fetch API. Demo lưu trong sessionStorage của tab, không ghi localStorage.
const KEY = "jwtNimbusSession";
const $ = id => document.getElementById(id);
const getSession = () => {
    try { return JSON.parse(sessionStorage.getItem(KEY)); } catch { return null; }
};
const setSession = value => sessionStorage.setItem(KEY, JSON.stringify(value));
const clearSession = () => sessionStorage.removeItem(KEY);
let refreshPromise = null;

function feedback(message, ok = false) {
    const box = $("feedback");
    box.textContent = message;
    box.className = "feedback" + (message ? (ok ? " success" : " error") : "");
}
async function request(path, method = "GET", data, access) {
    const headers = {Accept: "application/json"};
    if (access) headers.Authorization = "Bearer " + access;
    const options = {method, headers, cache: "no-store"};
    if (data !== undefined) {
        headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(data);
    }
    const res = await fetch(path, options);
    if (res.status === 204) return null;
    const body = await res.json().catch(() => ({}));
    if (!res.ok) {
        const error = new Error(body.message || "Yêu cầu thất bại (" + res.status + ")");
        error.status = res.status;
        throw error;
    }
    return body;
}
async function refreshSession() {
    if (refreshPromise) return refreshPromise;
    const current = getSession();
    if (!current?.refreshToken) throw new Error("Không có refresh token.");
    refreshPromise = (async () => {
        try {
            const next = await request("/auth/refresh", "POST", {refreshToken: current.refreshToken});
            setSession(next);
            return next;
        } catch (e) {
            if (e.status === 401 || e.status === 403) {
                clearSession();
                location.replace("/login");
            }
            throw e;
        } finally { refreshPromise = null; }
    })();
    return refreshPromise;
}
async function secureRequest(path, method = "GET", body) {
    const session = getSession();
    if (!session?.token) {
        location.replace("/login");
        throw new Error("Bạn cần đăng nhập.");
    }
    try { return await request(path, method, body, session.token); }
    catch (e) {
        if (e.status !== 401) throw e;
        const current = getSession();
        const next = current?.token !== session.token ? current : await refreshSession();
        return request(path, method, body, next.token);
    }
}
function initLogin() {
    let signup = false;
    function switchTab(value) {
        signup = value;
        $("signup-tab").classList.toggle("active", signup);
        $("login-tab").classList.toggle("active", !signup);
        $("name-field").hidden = !signup;
        $("fullName").required = signup;
        $("password").minLength = signup ? 8 : 1;
        $("password").autocomplete = signup ? "new-password" : "current-password";
        $("auth-submit").textContent = signup ? "Tạo tài khoản" : "Đăng nhập";
        $("form-title").textContent = signup ? "Tạo tài khoản mới" : "Chào mừng trở lại";
        $("form-subtitle").textContent = signup ? "Đăng ký để kiểm thử hệ thống xác thực." : "Đăng nhập để truy cập hồ sơ và quản lý token.";
        feedback("");
    }
    $("signup-tab").addEventListener("click", () => switchTab(true));
    $("login-tab").addEventListener("click", () => switchTab(false));
    $("auth-form").addEventListener("submit", async event => {
        event.preventDefault();
        const button = $("auth-submit");
        button.disabled = true;
        feedback("");
        try {
            const data = {email: $("email").value.trim(), password: $("password").value};
            if (signup) {
                data.fullName = $("fullName").value.trim();
                await request("/auth/signup", "POST", data);
                switchTab(false);
                feedback("Đăng ký thành công! Hãy đăng nhập.", true);
            } else {
                const pair = await request("/auth/login", "POST", data);
                setSession(pair);
                location.assign("/user/profile");
            }
        } catch (e) { feedback(e.message); }
        finally { button.disabled = false; }
    });
    if (getSession()?.token) location.replace("/user/profile");
}
function date(value) { return value ? new Date(value).toLocaleString("vi-VN") : "—"; }
function cell(row, value, className) {
    const td = row.insertCell(); td.textContent = value;
    if (className) td.className = className;
    return td;
}
function renderTokens(tokens) {
    $("token-count").textContent = tokens.length + " token";
    const body = $("token-rows"); body.replaceChildren();
    for (const t of tokens) {
        const row = body.insertRow();
        const id = cell(row, t.id, "token-id");
        if (t.current) { const current = document.createElement("span"); current.className = "tiny"; current.textContent = "Phiên hiện tại"; id.append(current); }
        cell(row, date(t.createdAt)); cell(row, date(t.accessExpiresAt)); cell(row, date(t.refreshExpiresAt));
        const state = row.insertCell();
        const tag = document.createElement("span"); tag.className = "status " + t.status.toLowerCase();
        tag.textContent = ({ACTIVE:"ĐANG HOẠT ĐỘNG", REVOKED:"ĐÃ THU HỒI", EXPIRED:"HẾT HẠN"})[t.status] || t.status;
        state.append(tag);
        const access = document.createElement("span"); access.className = "tiny"; access.textContent = "Access: " + t.accessStatus; state.append(access);
        cell(row, t.revokeReason || "—");
        const action = row.insertCell();
        if (t.status === "ACTIVE") {
            const button = document.createElement("button"); button.type = "button"; button.className = "danger";
            button.textContent = "Thu hồi";
            button.addEventListener("click", async () => {
                if (!confirm("Thu hồi phiên này? Cả access và refresh token sẽ mất hiệu lực.")) return;
                button.disabled = true;
                try {
                    if (t.id === getSession()?.tokenId) {
                        // Thu hồi phiên hiện tại bằng refresh token, kể cả khi access đã hết hạn.
                        await request("/auth/revoke", "POST", {refreshToken: getSession().refreshToken});
                        clearSession(); location.replace("/login"); return;
                    }
                    await secureRequest("/auth/tokens/" + encodeURIComponent(t.id), "DELETE");
                    await loadProfile(); feedback("Đã thu hồi token trong database.", true);
                } catch (e) { feedback(e.message); } finally { button.disabled = false; }
            });
            action.append(button);
        } else action.textContent = "—";
    }
}
function renderUsers(users) {
    $("user-count").textContent = users.length + " người dùng";
    const body = $("user-rows"); body.replaceChildren();
    for (const u of users) {
        const row = body.insertRow();
        cell(row, u.id); cell(row, u.fullName); cell(row, u.email); cell(row, date(u.createdAt));
    }
}
function showPair() {
    const session = getSession();
    $("access-value").value = session?.token || "";
    $("refresh-value").value = session?.refreshToken || "";
}
async function loadProfile() {
    const user = await secureRequest("/users/me");
    $("fullName").textContent = user.fullName; $("email").textContent = user.email;
    $("user-id").textContent = user.id; $("created-at").textContent = date(user.createdAt);
    const tokens = await secureRequest("/auth/tokens");
    renderTokens(tokens);
    renderUsers(await secureRequest("/users"));
    showPair();
}
function initProfile() {
    if (!getSession()?.token) { location.replace("/login"); return; }
    const busy = async (button, work) => {
        const controls = [$("refresh"), $("reload"), $("logout")];
        controls.forEach(control => control.disabled = true);
        feedback("");
        try { await work(); } catch (e) { feedback(e.message); }
        finally { controls.forEach(control => control.disabled = false); }
    };
    $("refresh").addEventListener("click", () => busy($("refresh"), async () => {
        await refreshSession();
        await loadProfile();
        feedback("Đã cấp một cặp token mới và thu hồi cặp cũ (ROTATED).", true);
    }));
    $("reload").addEventListener("click", () => busy($("reload"), async () => {
        await loadProfile(); feedback("Đã tải dữ liệu mới từ API.", true);
    }));
    $("logout").addEventListener("click", () => busy($("logout"), async () => {
        if (refreshPromise) await refreshPromise;
        const current = getSession();
        await request("/auth/revoke", "POST", {refreshToken: current.refreshToken});
        clearSession();
        location.replace("/login");
    }));
    busy($("reload"), loadProfile);
}
if (document.body.dataset.page === "login") initLogin();
else if (document.body.dataset.page === "profile") initProfile();
