package com.example.financeirogio;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private SessionManager sessao;

    private TextView txtSaldo;
    private TextView txtReceitas;
    private TextView txtDespesas;
    private LinearLayout listaTransacoes;
    private PizzaView pizza;

    private final List<JSONObject> transacoes = new ArrayList<>();
    private final List<String> categoriasCustom = new ArrayList<>();
    private final Map<String, Double> gastosPorCategoria = new LinkedHashMap<>();

    private static final String[] CATS_DESPESA = {
            "Alimentação", "Transporte", "Moradia", "Lazer", "Contas", "Saúde", "Outros"
    };
    private static final String[] CATS_ENTRADA = {
            "Salário", "Renda extra", "Venda", "Extra", "Outros"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        sessao = new SessionManager(this);

        pizza = findViewById(R.id.pizza);
        txtSaldo = findViewById(R.id.txtSaldo);
        txtReceitas = findViewById(R.id.txtReceitas);
        txtDespesas = findViewById(R.id.txtDespesas);
        listaTransacoes = findViewById(R.id.listaTransacoes);

        Button btnNovaTransacao = findViewById(R.id.btnNovaTransacao);
        Button btnNovaEntrada = findViewById(R.id.btnNovaEntrada);
        btnNovaTransacao.setOnClickListener(v -> abrirFormulario("despesa", null));
        btnNovaEntrada.setOnClickListener(v -> abrirFormulario("receita", null));

        findViewById(R.id.btnNavTransacoes).setOnClickListener(v -> {
            listaTransacoes.fullScroll(LinearLayout.FOCUS_UP);
            Toast.makeText(this, "Transações", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnNavMenu).setOnClickListener(v -> abrirMenu());

        if (sessao.possuiSessao()) {
            carregarDados();
        } else {
            pedirNome();
        }
    }

    // ==============================
    // LOGIN (nome do usuário)
    // ==============================

    private void pedirNome() {
        EditText campoNome = new EditText(this);
        campoNome.setHint("Seu nome");
        campoNome.setPadding(50, 30, 50, 10);

        new AlertDialog.Builder(this)
                .setTitle("FinanceiroGio")
                .setMessage("Digite seu nome para entrar:")
                .setView(campoNome)
                .setCancelable(false)
                .setPositiveButton("Entrar", (d, w) -> {
                    String nome = campoNome.getText().toString().trim();
                    if (nome.isEmpty()) {
                        Toast.makeText(this, "Informe seu nome!", Toast.LENGTH_SHORT).show();
                        pedirNome();
                        return;
                    }
                    ApiManager.entrarOuCriarUsuario(nome, new ApiManager.Callback() {
                        @Override
                        public void onSuccess(String resposta) {
                            runOnUiThread(() -> {
                                try {
                                    JSONObject usuario = new JSONObject(resposta);
                                    sessao.salvarUsuario(usuario.getLong("id"), nome);
                                    carregarDados();
                                } catch (Exception e) {
                                    Toast.makeText(MainActivity.this,
                                            "Erro ao identificar usuário", Toast.LENGTH_LONG).show();
                                }
                            });
                        }

                        @Override
                        public void onError(String erro) {
                            runOnUiThread(() ->
                                    Toast.makeText(MainActivity.this,
                                            "Sem conexão com o servidor: " + erro,
                                            Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .show();
    }

    // ==============================
    // CARGA DE DADOS (API REST)
    // ==============================

    private void carregarDados() {
        long uid = sessao.getUsuarioId();

        ApiManager.buscarCategorias(uid, new ApiManager.Callback() {
            @Override
            public void onSuccess(String resposta) {
                try {
                    JSONArray arr = new JSONArray(resposta);
                    categoriasCustom.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        String nome = arr.getJSONObject(i).optString("nome");
                        if (!nome.isEmpty()) categoriasCustom.add(nome);
                    }
                } catch (Exception ignorado) {}
                buscarTransacoes();
            }

            @Override
            public void onError(String erro) {
                buscarTransacoes();
            }
        });
    }

    private void buscarTransacoes() {
        ApiManager.buscarTransacoes(sessao.getUsuarioId(), new ApiManager.Callback() {
            @Override
            public void onSuccess(String resposta) {
                runOnUiThread(() -> {
                    try {
                        JSONArray arr = new JSONArray(resposta);
                        transacoes.clear();
                        for (int i = 0; i < arr.length(); i++) {
                            transacoes.add(arr.getJSONObject(i));
                        }
                        renderizar();
                        Toast.makeText(MainActivity.this,
                                "Dados carregados do servidor!", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this,
                                "Erro ao processar dados", Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onError(String erro) {
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this,
                                "Erro ao carregar dados: " + erro, Toast.LENGTH_LONG).show());
            }
        });
    }

    // ==============================
    // RENDERIZAÇÃO
    // ==============================

    private void renderizar() {
        double receitas = 0, despesas = 0;
        gastosPorCategoria.clear();
        listaTransacoes.removeAllViews();

        for (JSONObject t : transacoes) {
            String tipo = t.optString("tipo", "despesa");
            double valor = t.optDouble("valor", 0);
            String categoria = t.optString("categoria", "Outros");
            boolean entrada = "receita".equals(tipo);

            if (entrada) {
                receitas += valor;
            } else {
                despesas += valor;
                gastosPorCategoria.merge(categoria, valor, Double::sum);
            }

            adicionarItemLista(t);
        }

        pizza.setDados(gastosPorCategoria);
        txtReceitas.setText(formatarMoeda(receitas));
        txtDespesas.setText(formatarMoeda(despesas));
        txtSaldo.setText(formatarMoeda(receitas - despesas));
    }

    private void adicionarItemLista(JSONObject t) {
        boolean entrada = "receita".equals(t.optString("tipo", "despesa"));
        String nome = t.optString("descricao", "");
        double valor = t.optDouble("valor", 0);
        String categoria = t.optString("categoria", "Outros");

        TextView item = new TextView(this);
        item.setText(nome + "  " + (entrada ? "+ " : "- ") +
                formatarValor(valor) + " (" + categoria + ")");
        item.setTextColor(entrada ? Color.rgb(22, 131, 74) : Color.rgb(211, 47, 47));
        item.setTextSize(15);
        item.setPadding(16, 20, 16, 20);
        item.setBackgroundColor(Color.WHITE);
        item.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 0);

        item.setOnClickListener(v -> abrirOpcoes(t));
        listaTransacoes.addView(item, 0, params);
    }

    // ==============================
    // MENU DE NAVEGAÇÃO
    // ==============================

    private void abrirMenu() {
        String[] opcoes = {"🔄 Atualizar dados", "ℹ️ Sobre o app", "🚪 Sair"};
        new AlertDialog.Builder(this)
                .setTitle("Menu")
                .setItems(opcoes, (d, which) -> {
                    if (which == 0) {
                        carregarDados();
                        Toast.makeText(this, "Atualizando...", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        new AlertDialog.Builder(this)
                                .setTitle("FinanceiroGio")
                                .setMessage("Controle financeiro pessoal\n\nFeito por Giovana Servelo – RA 172317630\nVersão 1.0")
                                .setPositiveButton("OK", null)
                                .show();
                    } else {
                        sessao.limparSessao();
                        recreate();
                    }
                })
                .show();
    }

    // ==============================
    // OPÇÕES: DETALHES / EDITAR / EXCLUIR
    // ==============================

    private void abrirOpcoes(JSONObject t) {
        String[] opcoes = {"👁 Ver detalhes", "✎ Editar", "🗑 Excluir", "Cancelar"};
        new AlertDialog.Builder(this)
                .setTitle(t.optString("descricao", "Transação"))
                .setItems(opcoes, (d, which) -> {
                    if (which == 0) {
                        mostrarDetalhes(t);
                    } else if (which == 1) {
                        abrirFormulario(null, t);
                    } else if (which == 2) {
                        confirmarExclusao(t);
                    }
                })
                .show();
    }

    private void mostrarDetalhes(JSONObject t) {
        boolean entrada = "receita".equals(t.optString("tipo", "despesa"));
        String data = t.optString("data", "");
        String dataFmt = data.length() >= 10
                ? data.substring(8, 10) + "/" + data.substring(5, 7) + "/" + data.substring(0, 4)
                : data;

        new AlertDialog.Builder(this)
                .setTitle("Detalhes da transação")
                .setMessage(
                        "Descrição: " + t.optString("descricao") + "\n" +
                        "Tipo: " + (entrada ? "Receita" : "Despesa") + "\n" +
                        "Valor: " + formatarMoeda(t.optDouble("valor", 0)) + "\n" +
                        "Categoria: " + t.optString("categoria", "Outros") + "\n" +
                        "Data: " + dataFmt)
                .setPositiveButton("Fechar", null)
                .show();
    }

    private void confirmarExclusao(JSONObject t) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir transação")
                .setMessage("Excluir \"" + t.optString("descricao") + "\"?")
                .setPositiveButton("Excluir", (d, w) -> {
                    ApiManager.excluirTransacao(t.getLong("id"), new ApiManager.Callback() {
                        @Override
                        public void onSuccess(String resposta) {
                            runOnUiThread(() -> {
                                Toast.makeText(MainActivity.this,
                                        "Transação excluída!", Toast.LENGTH_SHORT).show();
                                buscarTransacoes();
                            });
                        }

                        @Override
                        public void onError(String erro) {
                            runOnUiThread(() ->
                                    Toast.makeText(MainActivity.this,
                                            "Erro ao excluir: " + erro, Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ==============================
    // FORMULÁRIO (criar / editar)
    // ==============================

    private void abrirFormulario(String tipoFixo, JSONObject existente) {
        boolean edicao = existente != null;
        String tipo = edicao
                ? existente.optString("tipo", "despesa")
                : tipoFixo;

        EditText nome = new EditText(this);
        nome.setHint("Descrição");
        nome.setInputType(InputType.TYPE_CLASS_TEXT);

        EditText valor = new EditText(this);
        valor.setHint("Valor (R$)");
        valor.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        Spinner spinnerTipo = new Spinner(this);
        ArrayAdapter<String> adapterTipo = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"Despesa", "Receita"});
        adapterTipo.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTipo.setAdapter(adapterTipo);
        spinnerTipo.setSelection("receita".equals(tipo) ? 1 : 0);

        Spinner categoria = new Spinner(this);
        String[] cats = montarCategorias(tipo);
        ArrayAdapter<String> adapterCat = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, cats);
        adapterCat.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categoria.setAdapter(adapterCat);

        if (edicao) {
            nome.setText(existente.optString("descricao", ""));
            valor.setText(String.valueOf(existente.optDouble("valor", 0)));
            String catAtual = existente.optString("categoria", "Outros");
            for (int i = 0; i < cats.length; i++) {
                if (cats[i].equals(catAtual)) {
                    categoria.setSelection(i);
                    break;
                }
            }
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 10, 40, 10);
        layout.addView(nome);
        layout.addView(valor);
        layout.addView(spinnerTipo);
        layout.addView(categoria);

        AlertDialog.Builder janela = new AlertDialog.Builder(this);
        janela.setTitle(edicao ? "Editar transação" :
                ("receita".equals(tipo) ? "Nova entrada" : "Nova despesa"));
        janela.setView(layout);
        janela.setNegativeButton("Cancelar", null);

        janela.setPositiveButton(edicao ? "Salvar" : "Cadastrar", (dialog, which) -> {
            String nomeTexto = nome.getText().toString().trim();
            String valorTexto = valor.getText().toString().trim();

            if (nomeTexto.isEmpty() || valorTexto.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos!", Toast.LENGTH_SHORT).show();
                return;
            }

            double valorNumerico;
            try {
                valorNumerico = Double.parseDouble(valorTexto.replace(",", "."));
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Digite um valor válido!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (valorNumerico <= 0) {
                Toast.makeText(this, "Digite um valor maior que zero!", Toast.LENGTH_SHORT).show();
                return;
            }

            String tipoSel = spinnerTipo.getSelectedItemPosition() == 1 ? "receita" : "despesa";
            String catSel = categoria.getSelectedItem().toString();
            String data = edicao
                    ? existente.optString("data", hoje())
                    : hoje();

            if (edicao) {
                ApiManager.atualizarTransacao(existente.getLong("id"), tipoSel,
                        nomeTexto, valorNumerico, catSel, data, callbackSalvo("Transação atualizada!"));
            } else {
                ApiManager.salvarTransacao(sessao.getUsuarioId(), tipoSel,
                        nomeTexto, valorNumerico, catSel, data, callbackSalvo("Transação cadastrada!"));
            }
        });

        janela.show();
    }

    private ApiManager.Callback callbackSalvo(String msgSucesso) {
        return new ApiManager.Callback() {
            @Override
            public void onSuccess(String resposta) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, msgSucesso, Toast.LENGTH_SHORT).show();
                    buscarTransacoes();
                });
            }

            @Override
            public void onError(String erro) {
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this,
                                "Erro ao salvar: " + erro, Toast.LENGTH_LONG).show());
            }
        };
    }

    private String[] montarCategorias(String tipo) {
        String[] base = "receita".equals(tipo) ? CATS_ENTRADA : CATS_DESPESA;
        List<String> lista = new ArrayList<>();
        for (String c : base) lista.add(c);
        for (String c : categoriasCustom) {
            boolean existe = false;
            for (String b : base) if (b.equals(c)) { existe = true; break; }
            if (!existe) lista.add(c);
        }
        return lista.toArray(new String[0]);
    }

    private String hoje() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // ==============================
    // FORMATAR VALORES
    // ==============================

    private String formatarMoeda(double valor) {
        return String.format(new Locale("pt", "BR"), "R$ %.2f", valor);
    }

    private String formatarValor(double valor) {
        return String.format(new Locale("pt", "BR"), "%.2f", valor);
    }
}
