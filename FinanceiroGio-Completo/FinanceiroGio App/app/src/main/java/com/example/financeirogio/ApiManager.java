package com.example.financeirogio;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Cliente HTTP para a API REST do FinanceiroGio (Spring Boot).
 *
 * Emulador Android:  http://10.0.2.2:8080  (localhost do PC)
 * Celular físico:   http://IP_DO_SEU_PC:8080  (mesma rede Wi-Fi)
 */
public class ApiManager {

    private static final String BASE_URL = "http://10.0.2.2:8080";
    private static final int TIMEOUT = 15000;

    public interface Callback {
        void onSuccess(String resposta);
        void onError(String erro);
    }

    // POST /api/usuarios/entrar  {"nome": "..."} -> usuario
    public static void entrarOuCriarUsuario(String nome, Callback callback) {
        JSONObject corpo = new JSONObject();
        try {
            corpo.put("nome", nome);
        } catch (Exception ignorado) {}
        requisicao("POST", "/api/usuarios/entrar", corpo, callback);
    }

    // GET /api/transacoes?usuarioId=
    public static void buscarTransacoes(long usuarioId, Callback callback) {
        requisicao("GET", "/api/transacoes?usuarioId=" + usuarioId, null, callback);
    }

    // GET /api/categorias?usuarioId=
    public static void buscarCategorias(long usuarioId, Callback callback) {
        requisicao("GET", "/api/categorias?usuarioId=" + usuarioId, null, callback);
    }

    // POST /api/transacoes
    public static void salvarTransacao(long usuarioId, String tipo, String descricao,
                                       double valor, String categoria, String data,
                                       Callback callback) {
        JSONObject corpo = new JSONObject();
        try {
            corpo.put("tipo", tipo);
            corpo.put("descricao", descricao);
            corpo.put("valor", valor);
            corpo.put("categoria", categoria);
            corpo.put("data", data);
            corpo.put("usuarioId", usuarioId);
        } catch (Exception ignorado) {}
        requisicao("POST", "/api/transacoes", corpo, callback);
    }

    // PUT /api/transacoes/{id}
    public static void atualizarTransacao(long id, String tipo, String descricao,
                                          double valor, String categoria, String data,
                                          Callback callback) {
        JSONObject corpo = new JSONObject();
        try {
            corpo.put("tipo", tipo);
            corpo.put("descricao", descricao);
            corpo.put("valor", valor);
            corpo.put("categoria", categoria);
            corpo.put("data", data);
        } catch (Exception ignorado) {}
        requisicao("PUT", "/api/transacoes/" + id, corpo, callback);
    }

    // DELETE /api/transacoes/{id}
    public static void excluirTransacao(long id, Callback callback) {
        requisicao("DELETE", "/api/transacoes/" + id, null, callback);
    }

    // ---------- infra HTTP ----------

    private static void requisicao(String metodo, String caminho,
                                   JSONObject corpo, Callback callback) {
        new Thread(() -> {
            HttpURLConnection conexao = null;
            try {
                URL url = new URL(BASE_URL + caminho);
                conexao = (HttpURLConnection) url.openConnection();
                conexao.setRequestMethod(metodo);
                conexao.setRequestProperty("Content-Type", "application/json");
                conexao.setRequestProperty("Accept", "application/json");
                conexao.setConnectTimeout(TIMEOUT);
                conexao.setReadTimeout(TIMEOUT);
                conexao.setDoOutput(corpo != null);

                if (corpo != null) {
                    try (OutputStream os = conexao.getOutputStream()) {
                        os.write(corpo.toString().getBytes(StandardCharsets.UTF_8));
                    }
                }

                int codigo = conexao.getResponseCode();

                BufferedReader leitor = new BufferedReader(
                        new InputStreamReader(
                                (codigo >= 200 && codigo < 300)
                                        ? conexao.getInputStream()
                                        : conexao.getErrorStream(),
                                StandardCharsets.UTF_8));

                StringBuilder resposta = new StringBuilder();
                String linha;
                while ((linha = leitor.readLine()) != null) {
                    resposta.append(linha);
                }
                leitor.close();

                if (codigo >= 200 && codigo < 300) {
                    callback.onSuccess(resposta.toString());
                } else {
                    callback.onError("Erro HTTP " + codigo + ": " + resposta);
                }

            } catch (Exception e) {
                Log.e("API", "Erro em " + metodo + " " + caminho, e);
                callback.onError(e.getMessage());
            } finally {
                if (conexao != null) {
                    conexao.disconnect();
                }
            }
        }).start();
    }
}
