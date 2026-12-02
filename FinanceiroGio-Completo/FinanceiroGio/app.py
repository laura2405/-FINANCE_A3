from flask import Flask, render_template, request, redirect, url_for, session, jsonify
from datetime import date, datetime
import json
import os

# ─────────────────────────────────────────────
#  Configuração do app
# ─────────────────────────────────────────────

app = Flask(__name__)
app.secret_key = "financeiro-gio-chave-secreta-2026"

# Arquivo onde todos os dados dos usuários ficam guardados
ARQUIVO_DADOS = os.path.join(os.path.dirname(__file__), "data.json")

# Categorias disponíveis com seus ícones e cores
CATEGORIAS = {
    "Alimentação":    {"icone": "🍽️",  "cor": "#6ee7b7"},
    "Contas":         {"icone": "📄",  "cor": "#fcd34d"},
    "Entretenimento": {"icone": "🎬",  "cor": "#c4b5fd"},
    "Lazer":          {"icone": "🎉",  "cor": "#c4b5fd"},
    "Moradia":        {"icone": "🏠",  "cor": "#fdba74"},
    "Transporte":     {"icone": "🚗",  "cor": "#fca5a5"},
    "Saúde":          {"icone": "❤️",  "cor": "#67e8f9"},
    "Educação":       {"icone": "📚",  "cor": "#93c5fd"},
    "Salário":        {"icone": "💼",  "cor": "#86efac"},
    "Renda extra":    {"icone": "💸",  "cor": "#bef264"},
    "Venda":          {"icone": "🏷️",  "cor": "#a7f3d0"},
    "Extra":          {"icone": "✨",  "cor": "#a3e635"},
    "Outros":         {"icone": "📦",  "cor": "#d9d9d9"},
}

# Transações de exemplo para novos usuários
TRANSACOES_EXEMPLO = [
    {"id": 1, "tipo": "receita",  "desc": "Salário",       "cat": "Salário",        "valor": 5500.00, "data": "2026-04-01"},
    {"id": 2, "tipo": "receita",  "desc": "Freelance",     "cat": "Extra",          "valor": 1200.00, "data": "2026-04-03"},
    {"id": 3, "tipo": "despesa",  "desc": "Supermercado",  "cat": "Alimentação",    "valor": 450.00,  "data": "2026-04-02"},
    {"id": 4, "tipo": "despesa",  "desc": "Conta de Luz",  "cat": "Contas",         "valor": 180.00,  "data": "2026-04-05"},
    {"id": 5, "tipo": "despesa",  "desc": "Netflix",       "cat": "Entretenimento", "valor": 55.90,   "data": "2026-04-06"},
    {"id": 6, "tipo": "despesa",  "desc": "Uber",          "cat": "Transporte",     "valor": 45.00,   "data": "2026-04-04"},
]

# ─────────────────────────────────────────────
#  Funções auxiliares
# ─────────────────────────────────────────────

def carregar_dados() -> dict:
    """Lê todos os dados do arquivo JSON. Retorna dicionário vazio se não existir."""
    if os.path.exists(ARQUIVO_DADOS):
        with open(ARQUIVO_DADOS, "r", encoding="utf-8") as f:
            return json.load(f)
    return {}


def salvar_dados(dados: dict) -> None:
    """Grava os dados atualizados no arquivo JSON."""
    with open(ARQUIVO_DADOS, "w", encoding="utf-8") as f:
        json.dump(dados, f, ensure_ascii=False, indent=2)


def _migrar_usuario_dict(dados: dict) -> bool:
    """Migra chaves antigas (inglês → português) em um dicionário de usuário."""
    alterado = False
    if "transactions" in dados and "transacoes" not in dados:
        dados["transacoes"] = dados.pop("transactions")
        alterado = True
    if "next_id" in dados and "proximo_id" not in dados:
        dados["proximo_id"] = dados.pop("next_id")
        alterado = True
    if "renda" not in dados:
        dados["renda"] = dados.pop("income", 0)
        alterado = True
    if "meta" not in dados:
        dados["meta"] = dados.pop("goal", 0)
        alterado = True
    if "transacoes" not in dados or not isinstance(dados["transacoes"], list):
        dados["transacoes"] = []
        alterado = True

    for t in dados["transacoes"]:
        if "type" in t and "tipo" not in t:
            t["tipo"] = t.pop("type")
            alterado = True

    return alterado


def normalizar_todos_dados(todos: dict) -> bool:
    """Garante IDs únicos globais de usuários e transações para compatibilidade com a API REST."""
    alterado = False
    maior_id_usuario = 0

    for dados in todos.values():
        if not isinstance(dados, dict):
            continue
        if _migrar_usuario_dict(dados):
            alterado = True
        uid = dados.get("id")
        if isinstance(uid, int) and uid > 0:
            maior_id_usuario = max(maior_id_usuario, uid)

    ids_usuarios_usados: set[int] = set()
    for dados in todos.values():
        if not isinstance(dados, dict):
            continue
        uid = dados.get("id")
        if not isinstance(uid, int) or uid <= 0 or uid in ids_usuarios_usados:
            maior_id_usuario += 1
            uid = maior_id_usuario
            dados["id"] = uid
            alterado = True
        ids_usuarios_usados.add(uid)

    # Garante IDs únicos globais para transações (necessário pois PUT/DELETE da API não enviam usuarioId)
    ids_tx_usados: set[int] = set()
    maior_tx_id = 0
    for dados in todos.values():
        if not isinstance(dados, dict):
            continue
        for t in dados.get("transacoes", []):
            tid = t.get("id")
            if isinstance(tid, int) and tid > 0:
                maior_tx_id = max(maior_tx_id, tid)

    for dados in todos.values():
        if not isinstance(dados, dict):
            continue
        for t in dados.get("transacoes", []):
            tid = t.get("id")
            if not isinstance(tid, int) or tid <= 0 or tid in ids_tx_usados:
                maior_tx_id += 1
                t["id"] = maior_tx_id
                tid = maior_tx_id
                alterado = True
            ids_tx_usados.add(tid)
        if dados.get("proximo_id", 1) <= maior_tx_id:
            dados["proximo_id"] = maior_tx_id + 1

    return alterado


def carregar_dados_normalizados() -> dict:
    """Carrega todos os dados e persiste migrações/IDs caso necessário."""
    todos = carregar_dados()
    if normalizar_todos_dados(todos):
        salvar_dados(todos)
    return todos


def proximo_usuario_id(todos: dict) -> int:
    """Retorna o próximo ID numérico único para um novo usuário."""
    return max(
        (d.get("id", 0) for d in todos.values() if isinstance(d, dict) and isinstance(d.get("id"), int)),
        default=0,
    ) + 1


def proximo_tx_id_global(todos: dict) -> int:
    """Retorna o próximo ID numérico único global para uma nova transação."""
    return max(
        (
            t.get("id", 0)
            for d in todos.values()
            if isinstance(d, dict)
            for t in d.get("transacoes", [])
            if isinstance(t.get("id"), int)
        ),
        default=0,
    ) + 1


def buscar_usuario_por_id(todos: dict, usuario_id: int) -> tuple[str | None, dict | None]:
    """Localiza (nome, dados) pelo ID numérico do usuário."""
    for nome, dados in todos.items():
        if isinstance(dados, dict) and dados.get("id") == usuario_id:
            return nome, dados
    return None, None


def buscar_transacao_por_id(todos: dict, tx_id: int) -> tuple[str | None, dict | None, int | None]:
    """Localiza (nome_usuario, dados_usuario, indice) de uma transação pelo ID."""
    for nome, dados in todos.items():
        if not isinstance(dados, dict):
            continue
        for idx, t in enumerate(dados.get("transacoes", [])):
            if t.get("id") == tx_id:
                return nome, dados, idx
    return None, None, None


def serializar_transacao_api(t: dict, usuario_id: int) -> dict:
    """Converte uma transação do formato web (desc/cat) para o formato da API Android."""
    return {
        "id":        t["id"],
        "tipo":      t.get("tipo", "despesa"),
        "descricao": t.get("desc", t.get("descricao", "")),
        "valor":     float(t.get("valor", 0)),
        "categoria": t.get("cat", t.get("categoria", "Outros")),
        "data":      t.get("data", date.today().strftime("%Y-%m-%d")),
        "usuarioId": usuario_id,
    }


def obter_usuario() -> dict | None:
    """Retorna os dados do usuário logado na sessão, ou None se não estiver logado."""
    nome = session.get("usuario")
    if not nome:
        return None
    return carregar_dados_normalizados().get(nome)


def salvar_usuario(dados_usuario: dict) -> None:
    """Salva os dados do usuário logado na sessão."""
    nome = session.get("usuario")
    if not nome:
        return
    todos = carregar_dados_normalizados()
    todos[nome] = dados_usuario
    salvar_dados(todos)


def saudacao_por_horario() -> str:
    """Retorna uma saudação de acordo com o horário atual (bom dia, boa tarde...)."""
    hora = datetime.now().hour
    if hora < 12:
        return "Bom dia"
    elif hora < 18:
        return "Boa tarde"
    else:
        return "Boa noite"


def formatar_brl(valor: float) -> str:
    """Formata um número float como moeda brasileira (R$ 1.234,56)."""
    return f"R$ {valor:,.2f}".replace(",", "X").replace(".", ",").replace("X", ".")


def calcular_resumo(transacoes: list) -> dict:
    """Calcula receitas, despesas, saldo e dados por categoria."""
    receitas = sum(t["valor"] for t in transacoes if t["tipo"] == "receita")
    despesas = sum(t["valor"] for t in transacoes if t["tipo"] == "despesa")
    saldo    = receitas - despesas

    # Agrupamento de despesas por categoria
    por_categoria: dict[str, float] = {}
    for t in transacoes:
        if t["tipo"] == "despesa":
            por_categoria[t["cat"]] = por_categoria.get(t["cat"], 0) + t["valor"]

    total_desp = sum(por_categoria.values())
    cats = [
        {
            "cat":   cat,
            "valor": valor,
            "pct":   round((valor / total_desp) * 100) if total_desp else 0,
            "cor":   CATEGORIAS.get(cat, {}).get("cor", "#d9d9d9"),
        }
        for cat, valor in por_categoria.items()
    ]

    return {
        "receitas": receitas,
        "despesas": despesas,
        "saldo":    saldo,
        "cats":     cats,
    }


def mensagem_motivacional(progresso_pct: float, saldo: float) -> dict:
    """Retorna uma mensagem personalizada com base na saúde financeira do usuário."""
    if progresso_pct >= 100:
        return {"emoji": "🎉", "titulo": "Meta atingida!", "texto": "Incrível! Você bateu sua meta de economia este mês.", "cor": "green"}
    elif progresso_pct >= 75:
        return {"emoji": "🔥", "titulo": "Quase lá!", "texto": "Falta pouco para bater sua meta. Continue assim!", "cor": "warning"}
    elif progresso_pct >= 50:
        return {"emoji": "💪", "titulo": "No caminho certo!", "texto": "Você já passou da metade da sua meta. Vai fundo!", "cor": "info"}
    elif saldo < 0:
        return {"emoji": "⚠️", "titulo": "Atenção!", "texto": "Suas despesas estão maiores que as receitas esse mês.", "cor": "danger"}
    else:
        return {"emoji": "📊", "titulo": "Acompanhe de perto!", "texto": "Registre suas transações para ter uma visão completa.", "cor": "neutral"}


# ─────────────────────────────────────────────
#  Rotas da aplicação
# ─────────────────────────────────────────────

@app.route("/", methods=["GET", "POST"])
def login():
    """Tela inicial: o usuário entra apenas com o nome."""
    if request.method == "POST":
        nome = request.form.get("nome", "").strip()
        if nome:
            session["usuario"] = nome
            todos = carregar_dados()
            # Novo usuário → vai configurar o perfil
            if nome not in todos:
                return redirect(url_for("perfil"))
            # Usuário existente → vai direto para o dashboard
            return redirect(url_for("dashboard"))

    return render_template("login.html")


@app.route("/perfil", methods=["GET", "POST"])
def perfil():
    """Tela de configuração inicial do perfil financeiro."""
    usuario = session.get("usuario")
    if not usuario:
        return redirect(url_for("login"))

    if request.method == "POST":
        renda = float(request.form.get("renda") or 0)
        meta  = float(request.form.get("meta")  or 0)

        todos = carregar_dados_normalizados()
        existente = todos.get(usuario, {})
        dados_usuario = {
            "id":         existente.get("id") or proximo_usuario_id(todos),
            "renda":      renda,
            "meta":       meta,
            "transacoes": [t.copy() for t in TRANSACOES_EXEMPLO],
            "proximo_id": len(TRANSACOES_EXEMPLO) + 1,
        }
        todos[usuario] = dados_usuario
        normalizar_todos_dados(todos)
        salvar_dados(todos)
        return redirect(url_for("dashboard"))

    return render_template("perfil.html", usuario=usuario)


@app.route("/dashboard")
def dashboard():
    """Painel principal com resumo financeiro e transações."""
    usuario = session.get("usuario")
    if not usuario:
        return redirect(url_for("login"))

    dados = obter_usuario()
    if not dados:
        return redirect(url_for("perfil"))

    # Ordena as transações mais recentes primeiro
    transacoes = sorted(dados["transacoes"], key=lambda t: t["data"], reverse=True)
    resumo     = calcular_resumo(transacoes)

    meta   = dados["meta"]
    renda  = dados["renda"]
    saldo  = resumo["saldo"]

    # Progresso em relação à meta de economia
    progresso_pct = min(100.0, (saldo / meta * 100)) if meta > 0 else 0
    meta_pct_renda = round((meta / renda) * 100, 1) if renda > 0 else 0

    # Mensagem motivacional personalizada
    motivacao = mensagem_motivacional(progresso_pct, saldo)

    return render_template(
        "dashboard.html",
        usuario=usuario,
        saudacao=saudacao_por_horario(),
        # Valores financeiros já formatados
        saldo_fmt=formatar_brl(saldo),
        receitas_fmt=formatar_brl(resumo["receitas"]),
        despesas_fmt=formatar_brl(resumo["despesas"]),
        economizado_fmt=formatar_brl(saldo),
        meta_fmt=formatar_brl(meta),
        renda_fmt=formatar_brl(renda),
        # Dados para cálculos no template
        progresso_pct=round(progresso_pct, 1),
        meta_pct_renda=meta_pct_renda,
        # Transações e categorias
        transacoes=transacoes,
        cat_data=resumo["cats"],
        categorias=CATEGORIAS,
        # Mensagem personalizada
        motivacao=motivacao,
        # Data de hoje para o modal
        hoje=date.today().strftime("%Y-%m-%d"),
    )


@app.route("/adicionar", methods=["POST"])
def adicionar_transacao():
    """Recebe o formulário do modal e adiciona uma nova transação."""
    usuario = session.get("usuario")
    if not usuario:
        return redirect(url_for("login"))

    todos = carregar_dados_normalizados()
    dados = todos.get(usuario)
    if not dados:
        return redirect(url_for("perfil"))

    # Lê os campos do formulário
    tipo  = request.form.get("tipo",  "despesa")
    desc  = request.form.get("desc",  "").strip()
    valor = float(request.form.get("valor") or 0)
    cat   = request.form.get("cat",   "").strip() or "Outros"
    data  = request.form.get("data",  date.today().strftime("%Y-%m-%d"))

    # Só adiciona se os campos obrigatórios estiverem preenchidos
    if desc and valor > 0:
        tx_id = proximo_tx_id_global(todos)
        nova = {
            "id":    tx_id,
            "tipo":  tipo,
            "desc":  desc,
            "cat":   cat,
            "valor": valor,
            "data":  data,
        }
        dados["transacoes"].append(nova)
        dados["proximo_id"] = tx_id + 1
        salvar_dados(todos)

    return redirect(url_for("dashboard"))


@app.route("/excluir/<int:tx_id>", methods=["POST"])
def excluir_transacao(tx_id: int):
    """Remove uma transação específica pelo ID."""
    dados = obter_usuario()
    if dados:
        dados["transacoes"] = [t for t in dados["transacoes"] if t["id"] != tx_id]
        salvar_usuario(dados)
    return redirect(url_for("dashboard"))


@app.route("/sair")
def sair():
    """Encerra a sessão do usuário e volta para o login."""
    session.clear()
    return redirect(url_for("login"))


# ─────────────────────────────────────────────
#  API REST para o app Android (FinanceiroGio App)
# ─────────────────────────────────────────────

@app.route("/api/usuarios/entrar", methods=["POST"])
def api_entrar_usuario():
    """Identifica ou cria um usuário pelo nome e retorna {id, nome}."""
    payload = request.get_json(silent=True) or {}
    nome = str(payload.get("nome", "")).strip()
    if not nome:
        return jsonify({"erro": "Nome é obrigatório"}), 400

    todos = carregar_dados_normalizados()
    if nome not in todos:
        todos[nome] = {
            "id":         proximo_usuario_id(todos),
            "renda":      0.0,
            "meta":       0.0,
            "transacoes": [],
            "proximo_id": 1,
        }
        salvar_dados(todos)

    return jsonify({"id": todos[nome]["id"], "nome": nome}), 200


@app.route("/api/categorias", methods=["GET"])
def api_listar_categorias():
    """Retorna as categorias disponíveis no painel web no formato [{nome}]."""
    usuario_id = request.args.get("usuarioId", type=int)
    nomes_cats = list(CATEGORIAS.keys())

    if usuario_id is not None:
        todos = carregar_dados_normalizados()
        _, dados = buscar_usuario_por_id(todos, usuario_id)
        if dados:
            for t in dados.get("transacoes", []):
                cat = str(t.get("cat", "")).strip()
                if cat and cat not in nomes_cats:
                    nomes_cats.append(cat)

    return jsonify([{"nome": nome} for nome in nomes_cats]), 200


@app.route("/api/transacoes", methods=["GET"])
def api_listar_transacoes():
    """Lista as transações do usuário no formato esperado pelo app Android."""
    usuario_id = request.args.get("usuarioId", type=int)
    if usuario_id is None:
        return jsonify({"erro": "usuarioId é obrigatório"}), 400

    todos = carregar_dados_normalizados()
    _, dados = buscar_usuario_por_id(todos, usuario_id)
    if dados is None:
        return jsonify({"erro": "Usuário não encontrado"}), 404

    transacoes = [serializar_transacao_api(t, usuario_id) for t in dados.get("transacoes", [])]
    return jsonify(transacoes), 200


@app.route("/api/transacoes", methods=["POST"])
def api_criar_transacao():
    """Cria uma nova transação a partir do app Android e salva em data.json."""
    payload = request.get_json(silent=True) or {}

    try:
        usuario_id = int(payload.get("usuarioId"))
    except (TypeError, ValueError):
        return jsonify({"erro": "usuarioId inválido"}), 400

    todos = carregar_dados_normalizados()
    _, dados = buscar_usuario_por_id(todos, usuario_id)
    if dados is None:
        return jsonify({"erro": "Usuário não encontrado"}), 404

    tipo = str(payload.get("tipo", "despesa")).strip().lower()
    if tipo not in ("receita", "despesa"):
        tipo = "despesa"

    descricao = str(payload.get("descricao", "")).strip()
    categoria = str(payload.get("categoria", "Outros")).strip() or "Outros"
    data_tx   = str(payload.get("data") or "").strip() or date.today().strftime("%Y-%m-%d")

    try:
        valor = float(payload.get("valor", 0))
    except (TypeError, ValueError):
        valor = 0.0

    if not descricao or valor <= 0:
        return jsonify({"erro": "Descrição e valor maior que zero são obrigatórios"}), 400

    tx_id = proximo_tx_id_global(todos)
    nova = {
        "id":    tx_id,
        "tipo":  tipo,
        "desc":  descricao,
        "cat":   categoria,
        "valor": valor,
        "data":  data_tx,
    }
    dados["transacoes"].append(nova)
    dados["proximo_id"] = tx_id + 1
    salvar_dados(todos)

    return jsonify(serializar_transacao_api(nova, usuario_id)), 201


@app.route("/api/transacoes/<int:tx_id>", methods=["PUT"])
def api_atualizar_transacao(tx_id: int):
    """Atualiza uma transação existente pelo ID."""
    payload = request.get_json(silent=True) or {}

    todos = carregar_dados_normalizados()
    _, dados, idx = buscar_transacao_por_id(todos, tx_id)
    if dados is None or idx is None:
        return jsonify({"erro": "Transação não encontrada"}), 404

    tx = dados["transacoes"][idx]

    tipo = str(payload.get("tipo", tx.get("tipo", "despesa"))).strip().lower()
    if tipo not in ("receita", "despesa"):
        tipo = tx.get("tipo", "despesa")

    descricao = str(payload.get("descricao", tx.get("desc", ""))).strip()
    categoria = str(payload.get("categoria", tx.get("cat", "Outros"))).strip() or "Outros"
    data_tx   = str(payload.get("data", tx.get("data", date.today().strftime("%Y-%m-%d")))).strip()

    try:
        valor = float(payload.get("valor", tx.get("valor", 0)))
    except (TypeError, ValueError):
        valor = 0.0

    if not descricao or valor <= 0:
        return jsonify({"erro": "Descrição e valor maior que zero são obrigatórios"}), 400

    tx["tipo"]  = tipo
    tx["desc"]  = descricao
    tx["cat"]   = categoria
    tx["valor"] = valor
    tx["data"]  = data_tx
    salvar_dados(todos)

    return jsonify(serializar_transacao_api(tx, dados["id"])), 200


@app.route("/api/transacoes/<int:tx_id>", methods=["DELETE"])
def api_excluir_transacao(tx_id: int):
    """Exclui uma transação existente pelo ID."""
    todos = carregar_dados_normalizados()
    _, dados, idx = buscar_transacao_por_id(todos, tx_id)
    if dados is None or idx is None:
        return jsonify({"erro": "Transação não encontrada"}), 404

    dados["transacoes"].pop(idx)
    salvar_dados(todos)
    return jsonify({"ok": True, "id": tx_id}), 200


# ─────────────────────────────────────────────
#  Execução local
# ─────────────────────────────────────────────

if __name__ == "__main__":
    # Porta 8080 e host 0.0.0.0 para atender tanto o navegador quanto o app Android (10.0.2.2:8080)
    app.run(debug=True, host="0.0.0.0", port=8080)
