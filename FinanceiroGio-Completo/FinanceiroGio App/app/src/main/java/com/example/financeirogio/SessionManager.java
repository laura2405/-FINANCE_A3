package com.example.financeirogio;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Guarda localmente o usuário logado na API Spring Boot
 * (id + nome), equivalente à sessão do app web.
 */
public class SessionManager {

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getSharedPreferences(
                "FinanceiroGioSessao",
                Context.MODE_PRIVATE
        );
    }

    public void salvarUsuario(long usuarioId, String nome) {
        preferences.edit()
                .putLong("usuario_id", usuarioId)
                .putString("nome", nome)
                .apply();
    }

    public String getNome() {
        return preferences.getString("nome", "");
    }

    public long getUsuarioId() {
        return preferences.getLong("usuario_id", -1);
    }

    public boolean possuiSessao() {
        return getUsuarioId() > 0;
    }

    public void limparSessao() {
        preferences.edit().clear().apply();
    }
}
