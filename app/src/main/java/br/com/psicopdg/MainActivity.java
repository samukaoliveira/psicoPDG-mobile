package br.com.psicopdg;

import static br.com.psicopdg.Rules.*;

import android.app.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import org.json.*;

public final class MainActivity extends Activity {

    static final String[] METHODS = { "PIX", "DINHEIRO", "CARTAO" };
    static final String[] STATUS = { "AGENDADA", "CONFIRMADA", "REALIZADA", "FALTOU", "CANCELADA" };
    static final int INK = 0xff213e39,
        PINE = 0xff146759,
        MINT = 0xffdef2e9,
        MUTED = 0xff5a716d;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Api api = new Api();
    private final List<JSONObject> patients = new ArrayList<>(),
        bills = new ArrayList<>(),
        visits = new ArrayList<>();
    private JSONObject data;
    private LocalDate day = today();
    private LinearLayout content;
    private ScrollView scroll;
    private boolean busy, detail;
    private int page;
    private long lastAction;

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        lastAction = android.os.SystemClock.elapsedRealtime();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkIdle();
    }

    private void checkIdle() {
        if (
            data != null && !busy && android.os.SystemClock.elapsedRealtime() - lastAction >= 1_800_000L
        ) login();
    }

    private final Runnable lock = new Runnable() {
        public void run() {
            checkIdle();
            scroll.postDelayed(this, 15000);
        }
    };

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        scroll = new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(22), dp(18), dp(32));
        scroll.addView(content);
        setContentView(scroll);
        scroll.postDelayed(lock, 15000);
        login();
    }

    @Override
    protected void onDestroy() {
        scroll.removeCallbacks(lock);
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!busy && detail) home();
        else if (!busy) super.onBackPressed();
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private <T extends View> T add(T v) {
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(9);
        content.addView(v, params);
        return v;
    }

    private TextView text(String s, int size, int color) {
        var v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        if (size >= 17) v.setTypeface(Typeface.DEFAULT_BOLD);
        return add(v);
    }

    private void info(String s) {
        text(s, 14, MUTED);
    }

    private TextView button(String label, boolean primary, Runnable action) {
        var v = new TextView(this);
        v.setText(label);
        v.setTextSize(15);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(primary ? Color.WHITE : PINE);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(7), dp(13), dp(7), dp(13));
        v.setMinHeight(dp(48));
        var bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(primary ? PINE : MINT);
        v.setBackground(bg);
        v.setOnClickListener(x -> {
            if (!busy) action.run();
        });
        v.setFocusable(true);
        return v;
    }

    private void action(String label, Runnable run) {
        add(button(label, true, run));
    }

    private void link(String label, Runnable run) {
        add(button(label, false, run));
    }

    private void card(String line, String sub, Runnable run) {
        TextView view = button(line + "\n" + sub, false, run);
        view.setGravity(Gravity.START);
        view.setLineSpacing(dp(4), 1);
        view.setPadding(dp(16), dp(15), dp(16), dp(15));
        ((GradientDrawable) view.getBackground()).setColor(Color.WHITE);
        add(view);
    }

    private void row(View... controls) {
        var line = add(new LinearLayout(this));
        for (View v : controls) {
            var lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            line.addView(v, lp);
        }
    }

    private EditText field(String title, String value, int limit) {
        info(title);
        var ed = add(new EditText(this));
        ed.setSingleLine(true);
        ed.setTextColor(INK);
        ed.setTextSize(17);
        ed.setFilters(new InputFilter[] { new InputFilter.LengthFilter(limit) });
        ed.setText(value);
        return ed;
    }

    private Spinner select(String title, String[] values, int initial) {
        info(title);
        Spinner sp = add(new Spinner(this));
        var adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(adapter);
        sp.setSelection(Math.max(0, initial));
        sp.setMinimumHeight(dp(46));
        return sp;
    }

    private void watch(Spinner sp, Runnable f) {
        sp.setOnItemSelectedListener(
            new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                    f.run();
                }

                public void onNothingSelected(AdapterView<?> a) {}
            }
        );
    }

    private Spinner codes(String title, String[] values, String current) {
        String[] names = Arrays.stream(values).map(Rules::label).toArray(String[]::new);
        return select(title, names, Arrays.asList(values).indexOf(current));
    }

    private void start(String title, boolean child) {
        detail = child;
        content.removeAllViews();
        scroll.scrollTo(0, 0);
        if (child) link("‹ Voltar", this::home);
        text(title, 26, INK);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void loadList(List<JSONObject> dest, String key) {
        dest.clear();
        JSONArray items = data.optJSONArray(key);
        for (int i = 0; i < items.length(); i++) dest.add(items.optJSONObject(i));
    }

    private void run(Callable<JSONObject> task, Runnable success) {
        if (busy) return;
        busy = true;
        var progress = add(new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal));
        progress.setIndeterminate(true);
        worker.execute(() -> {
            try {
                var result = task.call();
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    busy = false;
                    content.removeView(progress);
                    if (result.has("revision")) {
                        lastAction = android.os.SystemClock.elapsedRealtime();
                        data = result;
                        api.revision = data.optLong("revision");
                        loadList(patients, "patients");
                        loadList(bills, "bills");
                        loadList(visits, "visits");
                    }
                    success.run();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    busy = false;
                    content.removeView(progress);
                    if (error instanceof Api.Rejected e) {
                        if (e.code == 401 || e.code == 403) login();
                        toast(e.getMessage());
                    } else toast("Não foi possível conectar. Confira a URL e a conexão.");
                });
            }
        });
    }

    private void send(String path, Map<String, Object> form, Runnable success) {
        String body = new JSONObject(form).toString();
        run(() -> api.request(path.contains("/") ? "PUT" : "POST", path, body), success);
    }

    private void login() {
        api = new Api();
        data = null;
        page = 0;
        patients.clear();
        visits.clear();
        bills.clear();
        start("PsicoPDG", false);
        info("Acesse seu consultório");
        var prefs = getPreferences(MODE_PRIVATE);
        EditText url = field("Endereço do servidor", prefs.getString("origin", ""), 240);
        url.setHint("https://agenda.exemplo.com");
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText user = field("Usuário", "", 120);
        EditText pass = field("Senha", "", 72);
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        action("Entrar", () -> {
            String address = url.getText().toString(),
                u = user.getText().toString(),
                p = pass.getText().toString();
            try {
                Api.validate(address);
            } catch (Exception e) {
                toast("Use o endereço HTTPS do consultório, sem /api.");
                return;
            }
            pass.setText("");
            run(
                () -> api.login(address, u, p),
                () -> {
                    prefs.edit().putString("origin", address).apply();
                    home();
                }
            );
        });
    }

    private JSONObject find(List<JSONObject> list, long id) {
        for (var item : list) if (item.optLong("id") == id) return item;
        throw new IllegalStateException("Registro ausente");
    }

    private JSONObject bill(JSONObject v) {
        return find(bills, v.optLong("billId"));
    }

    private JSONObject patient(JSONObject b) {
        return find(patients, b.optLong("patientId"));
    }

    private void go(int next) {
        page = next;
        home();
    }

    private void home() {
        start("PsicoPDG", false);
        info(data.optString("name") + "  ·  Psicopedagogia");
        row(
            button("Agenda", page == 0, () -> go(0)),
            button("Pacientes", page == 1, () -> go(1)),
            button("Financeiro", page == 2, () -> go(2))
        );
        if (page == 0) agenda();
        else if (page == 1) directory();
        else finance();
        if (!data.optString("address").isEmpty()) info(data.optString("address"));
        row(
            button("Atualizar", false, () -> run(() -> api.request("GET", "state", null), this::home)),
            button("Sair", false, () -> {
                Api old = api;
                login();
                worker.execute(() -> {
                    try {
                        old.request("POST", "logout", "{}");
                    } catch (Exception ignored) {
                        /* session expires */
                    }
                });
            })
        );
    }

    private void pick(LocalDate d, Consumer<LocalDate> choose) {
        new DatePickerDialog(
            this,
            (v, y, m, n) -> choose.accept(LocalDate.of(y, m + 1, n)),
            d.getYear(),
            d.getMonthValue() - 1,
            d.getDayOfMonth()
        ).show();
    }

    private void agenda() {
        text(day.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BR)), 20, INK);
        row(
            button("‹ Dia", false, () -> {
                day = day.minusDays(1);
                home();
            }),
            button("Hoje", false, () -> {
                day = today();
                home();
            }),
            button("Dia ›", false, () -> {
                day = day.plusDays(1);
                home();
            })
        );
        link("Escolher data  ·  " + day.format(DATE), () ->
            pick(day, d -> {
                day = d;
                home();
            })
        );
        action("+ Agendar sessão", () -> booking(0));
        int n = 0;
        for (var v : visits)
            if (v.optString("starts").startsWith(day.toString())) {
                n++;
                visitCard(v, false);
            }
        if (n == 0) info("Nenhuma sessão neste dia.");
    }

    private void visitCard(JSONObject v, boolean history) {
        var b = bill(v);
        String start = v.optString("starts");
        String title = history
            ? date(start) + "  ·  " + start.substring(11, 16)
            : start.substring(11, 16) + "  ·  " + patient(b).optString("name");
        String subtitle =
            label(b.optString("kind")) +
            (b.optString("kind").equals("PACOTE") ? " " + v.optInt("ordinal") + "/4" : "") +
            "  ·  " +
            label(v.optString("status"));
        if (history && !v.optString("notes").isEmpty()) subtitle += "\n" + v.optString("notes");
        card(title, subtitle, () -> edit(v));
    }

    private void directory() {
        action("+ Novo paciente", () -> register(null, false));
        if (patients.isEmpty()) info("Cadastre o primeiro paciente.");
        for (var p : patients)
            card(p.optString("name"), "Responsável · " + p.optString("guardian"), () -> history(p));
    }

    private void history(JSONObject p) {
        start(p.optString("name"), true);
        info("Responsável · " + p.optString("guardian") + "\n" + p.optString("phone"));
        link("Editar cadastro", () -> register(p, false));
        action("+ Agendar sessão", () -> booking(p.optLong("id")));
        long count = visits
            .stream()
            .filter(v -> patient(bill(v)) == p && v.optString("status").equals("REALIZADA"))
            .count();
        text("Histórico · " + count + " realizadas", 19, INK);
        for (int i = visits.size() - 1; i >= 0; i--) {
            var v = visits.get(i);
            if (patient(bill(v)) == p) visitCard(v, true);
        }
    }

    private void register(JSONObject old, boolean next) {
        var p = old == null ? new JSONObject() : old;
        start(old == null ? "Novo paciente" : "Editar cadastro", true);
        var name = field("Nome do paciente", p.optString("name"), 120);
        var guardian = field("Nome do responsável", p.optString("guardian"), 120);
        var phone = field("Telefone (opcional)", p.optString("phone"), 30);
        var prior = new CheckBox(this);
        prior.setText("Anamnese realizada antes do cadastro");
        prior.setChecked(p.optBoolean("prior"));
        if (old == null) add(prior);
        action("Salvar", () -> {
            if (name.length() == 0 || guardian.length() == 0) {
                toast("Informe os dois nomes.");
                return;
            }
            var form = new HashMap<String, Object>();
            form.put("id", p.optLong("id"));
            form.put("name", name.getText().toString());
            form.put("guardian", guardian.getText().toString());
            form.put("phone", phone.getText().toString());
            form.put("prior", prior.isChecked());
            send("patients", form, () -> {
                if (next) booking(
                    patients
                        .stream()
                        .mapToLong(item -> item.optLong("id"))
                        .max()
                        .orElse(0)
                );
                else home();
            });
        });
    }

    private final class Schedule {

        LocalDate date;
        LocalTime time;
        Runnable changed = () -> {};

        Schedule(LocalDate d, LocalTime t) {
            date = d;
            time = t;
            TextView when = button(d.format(DATE), false, () -> {});
            TextView clock = button(t.toString(), false, () -> {});
            when.setOnClickListener(v ->
                pick(date, n -> {
                    date = n;
                    when.setText(n.format(DATE));
                    changed.run();
                })
            );
            clock.setOnClickListener(v ->
                new TimePickerDialog(
                    MainActivity.this,
                    (w, h, m) -> {
                        time = LocalTime.of(h, m);
                        clock.setText(time.toString());
                    },
                    time.getHour(),
                    time.getMinute(),
                    true
                ).show()
            );
            row(when, clock);
        }

        String iso() {
            return date + "T" + time;
        }
    }

    private boolean needsFirst(JSONObject p) {
        if (p.optBoolean("prior")) return false;
        for (var v : visits) {
            String status = v.optString("status");
            if (
                !status.equals("CANCELADA") &&
                !status.equals("FALTOU") &&
                patient(bill(v)) == p &&
                bill(v).optString("kind").equals("ANAMNESE")
            ) return false;
        }
        return true;
    }

    private void booking(long id) {
        if (patients.isEmpty()) {
            register(null, true);
            return;
        }
        start("Agendar sessão", true);
        info("Atendimento psicopedagógico · 50 min");
        var names = patients
            .stream()
            .map(p -> p.optString("name") + " · " + p.optString("guardian"))
            .toArray(String[]::new);
        var whom = select("Paciente", names, id == 0 ? 0 : patients.indexOf(find(patients, id)));
        link("+ Novo paciente", () -> register(null, true));
        var timing = new Schedule(day, LocalTime.of(9, 0));
        var kind = codes("Modalidade", new String[] { "INDIVIDUAL", "PACOTE" }, "INDIVIDUAL");
        Supplier<String> selectedKind = () ->
            needsFirst(patients.get(whom.getSelectedItemPosition()))
                ? "ANAMNESE"
                : kind.getSelectedItemPosition() == 1
                  ? "PACOTE"
                  : "INDIVIDUAL";
        var method = codes("Pagamento", METHODS, "PIX");
        var preview = text("", 16, PINE);
        Runnable show = () -> {
            String k = selectedKind.get();
            String value = money(price(k, METHODS[method.getSelectedItemPosition()]));
            if (k.equals("PACOTE")) {
                String dates = "";
                for (int i = 0; i < 4; i++) dates += "\n" + timing.date.plusWeeks(i).format(DATE);
                preview.setText(value + " · Total de 4 sessões semanais" + dates);
            } else preview.setText(
                value + " · Pagamento no dia" + (k.equals("ANAMNESE") ? "\nSomente o responsável." : "")
            );
        };
        Runnable choose = () -> {
            boolean first = needsFirst(patients.get(whom.getSelectedItemPosition()));
            String[] options = first ? new String[] { "Anamnese" } : new String[] { "Individual", "Pacote" };
            var adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            kind.setAdapter(adapter);
            kind.setEnabled(!first);
            kind.setSelection(0);
            show.run();
        };
        timing.changed = show;
        watch(whom, choose);
        watch(kind, show);
        watch(method, show);
        choose.run();
        action("Confirmar agendamento", () -> {
            var form = new HashMap<String, Object>();
            form.put("patientId", patients.get(whom.getSelectedItemPosition()).optLong("id"));
            form.put("starts", timing.iso());
            form.put("kind", selectedKind.get());
            form.put("method", METHODS[method.getSelectedItemPosition()]);
            LocalDate chosen = timing.date;
            send("bookings", form, () -> {
                day = chosen;
                go(0);
            });
        });
    }

    private String description(JSONObject b) {
        return (
            label(b.optString("kind")) +
            (b.optString("kind").equals("PACOTE") ? " · " + b.optInt("completed") + "/4 realizadas" : "")
        );
    }

    private void edit(JSONObject v) {
        var b = bill(v);
        var p = patient(b);
        start(p.optString("name"), true);
        info("Responsável · " + p.optString("guardian") + "\n" + description(b) + " · 50 min");
        var start = LocalDateTime.parse(v.optString("starts"));
        var timing = new Schedule(start.toLocalDate(), start.toLocalTime());
        var status = codes("Situação", STATUS, v.optString("status"));
        var notes = field("Evolução e observações", v.optString("notes"), 12000);
        notes.setSingleLine(false);
        notes.setMinLines(3);
        notes.setGravity(Gravity.TOP);
        notes.setInputType(
            InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        );
        action("Salvar sessão", () -> {
            var form = new HashMap<String, Object>();
            form.put("starts", timing.iso());
            form.put("status", STATUS[status.getSelectedItemPosition()]);
            form.put("notes", notes.getText().toString());
            LocalDate chosen = timing.date;
            send("visits/" + v.optLong("id"), form, () -> {
                day = chosen;
                home();
            });
        });
        info("Salve as alterações antes de abrir outra tela.");
        if (!b.optBoolean("voided")) link(
            (b.isNull("paidOn") ? "Receber · " : "Pago · ") + money(b.optInt("amount")),
            () -> payment(b)
        );
        link("Histórico", () -> history(p));
    }

    private void finance() {
        long paid = 0,
            due = 0;
        for (var b : bills)
            if (!b.optBoolean("voided")) {
                if (b.isNull("paidOn")) due += b.optInt("amount");
                else paid += b.optInt("amount");
            }
        text("A receber   " + money(due), 19, INK);
        text("Recebido   " + money(paid), 19, PINE);
        if (!data.optString("pix").isEmpty()) info("Pix · " + data.optString("pix"));
        for (var b : bills)
            if (!b.optBoolean("voided")) {
                String situation = b.isNull("paidOn")
                    ? "Vence em " + date(b.optString("due", ""))
                    : "Pago em " + date(b.optString("paidOn"));
                card(
                    patient(b).optString("name") + "  ·  " + money(b.optInt("amount")),
                    description(b) + "\n" + situation,
                    () -> payment(b)
                );
            }
    }

    private void payment(JSONObject b) {
        start("Pagamento", true);
        info(patient(b).optString("name") + " · " + description(b));
        var paid = select("Situação", new String[] { "Pendente", "Pago" }, b.isNull("paidOn") ? 0 : 1);
        var method = codes("Forma de pagamento", METHODS, b.optString("method"));
        var value = text(money(b.optInt("amount")), 22, PINE);
        watch(method, () ->
            value.setText(money(price(b.optString("kind"), METHODS[method.getSelectedItemPosition()])))
        );
        action("Salvar pagamento", () -> {
            var form = new HashMap<String, Object>();
            form.put("method", METHODS[method.getSelectedItemPosition()]);
            form.put("paid", paid.getSelectedItemPosition() == 1);
            send("bills/" + b.optLong("id"), form, this::home);
        });
    }
}
