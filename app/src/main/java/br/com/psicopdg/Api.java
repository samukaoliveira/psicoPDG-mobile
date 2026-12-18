package br.com.psicopdg;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Session cookies and CSRF token live only in memory. All calls run on a single worker. */
final class Api {

    private String origin,
        csrf = "";
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);

    static final class Rejected extends IOException {

        final int code;

        Rejected(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    static String validate(String raw) throws IOException {
        URL url = new URL(raw.trim());
        String host = url.getHost();
        boolean local = host.equals("127.0.0.1") || host.equals("10.0.2.2");
        if (
            host.isEmpty() ||
            !(url.getProtocol().equals("https") || (local && url.getProtocol().equals("http"))) ||
            url.getUserInfo() != null ||
            url.getQuery() != null ||
            url.getRef() != null ||
            !(url.getPath().isEmpty() || url.getPath().equals("/"))
        ) throw new IOException("Informe a origem HTTPS sem caminho.");
        return url.getProtocol() + "://" + url.getAuthority();
    }

    JSONObject login(String address, String user, String password) throws Exception {
        cookies.getCookieStore().removeAll();
        origin = validate(address);
        csrf = request("GET", "csrf", null).getString("token");
        request(
            "POST",
            "login",
            "username=" +
                URLEncoder.encode(user, "UTF-8") +
                "&password=" +
                URLEncoder.encode(password, "UTF-8")
        );
        csrf = request("GET", "csrf", null).getString("token");
        return request("GET", "state", null);
    }

    long revision;

    JSONObject request(String verb, String path, String body) throws Exception {
        URI uri = new URI(origin + "/api/" + path);
        HttpURLConnection http = (HttpURLConnection) uri.toURL().openConnection();
        try {
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setConnectTimeout(12000);
            http.setReadTimeout(20000);
            http.setRequestMethod(verb);
            for (var header : cookies.get(uri, java.util.Collections.emptyMap()).entrySet())
                http.setRequestProperty(header.getKey(), String.join("; ", header.getValue()));
            if (body != null) {
                http.setRequestProperty("X-CSRF-TOKEN", csrf);
                http.setRequestProperty("X-Revision", Long.toString(revision));
                http.setRequestProperty(
                    "Content-Type",
                    path.equals("login") ? "application/x-www-form-urlencoded" : "application/json"
                );
                http.setDoOutput(true);
                try (OutputStream out = http.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = http.getResponseCode();
            cookies.put(uri, http.getHeaderFields());
            if (code == 204) return new JSONObject();
            if (code == 401 || code == 403) throw new Rejected(
                code,
                path.equals("login") ? "Confira o usuário e a senha." : "Entre novamente."
            );
            if (code != 200 && code != 409) throw new Rejected(
                code,
                "Confira os dados e o endereço da API (" + code + ")."
            );
            try (
                BufferedReader in = new BufferedReader(
                    new InputStreamReader(
                        code == 200 ? http.getInputStream() : http.getErrorStream(),
                        StandardCharsets.UTF_8
                    )
                )
            ) {
                StringBuilder json = new StringBuilder();
                for (String line; (line = in.readLine()) != null; ) json.append(line);
                JSONObject value = new JSONObject(json.toString());
                if (code == 409) throw new Rejected(code, value.optString("message"));
                return value;
            }
        } finally {
            http.disconnect();
        }
    }
}
