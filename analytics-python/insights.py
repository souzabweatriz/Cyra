"""Gera leituras objetivas a partir dos indicadores calculados."""


def _percentual(parte: float, total: float) -> float:
    return (parte / total * 100) if total else 0


def _brl(valor: float) -> str:
    return f"R$ {valor:,.2f}".replace(",", "X").replace(".", ",").replace("X", ".")


def gerar(resultado: dict) -> list[str]:
    resumo = resultado["resumo"]
    clientes = resumo.get("clientes", 0)
    faturamento_total = resumo.get("faturamentoTotal", 0) or 0
    frases: list[str] = []

    if clientes:
        frases.append(
            f"A carteira tem {clientes} clientes válidos e faturamento anual de "
            f"{_brl(faturamento_total)}, com média de {_brl(resumo.get('media', 0) or 0)} por cliente."
        )

    segmentos = resultado.get("porSegmento", [])
    if segmentos:
        lider = segmentos[0]
        participacao = _percentual(lider.get("clientes", 0), clientes)
        frases.append(
            f"O segmento {lider['categoria']} concentra a maior carteira: "
            f"{lider['clientes']} clientes ({participacao:.1f}%)."
        )

    media = float(resumo.get("media", 0) or 0)
    mediana = float(resumo.get("mediana", 0) or 0)
    if clientes:
        if media > mediana:
            frases.append(
                f"A média de faturamento ({_brl(media)}) é maior que a mediana "
                f"({_brl(mediana)}): faturamentos altos elevam a média, então a mediana "
                "descreve melhor o cliente típico."
            )
        elif media < mediana:
            frases.append(
                f"A média de faturamento ({_brl(media)}) é menor que a mediana "
                f"({_brl(mediana)}); a mediana indica o valor central da carteira."
            )
        else:
            frases.append(
                f"A média e a mediana do faturamento são iguais ({_brl(media)}), "
                "indicando valores centrais próximos nesta carteira."
            )

    niveis = {item.get("categoria"): item for item in resultado.get("porNivel", [])}
    nivel_a = niveis.get("A")
    if clientes and nivel_a and nivel_a.get("clientes", 0):
        quantidade_a = nivel_a.get("clientes", 0)
        percentual_clientes_a = _percentual(quantidade_a, clientes)
        percentual_faturamento_a = _percentual(nivel_a.get("faturamento", 0), faturamento_total)
        frases.append(
            f"Os {quantidade_a} clientes nível A representam {percentual_faturamento_a:.1f}% "
            f"do faturamento total, com {percentual_clientes_a:.1f}% dos clientes."
        )

    top_clientes = resultado.get("topClientes", [])
    if faturamento_total and top_clientes:
        total_top = sum(float(item.get("faturamento", 0) or 0) for item in top_clientes[:5])
        concentracao = _percentual(total_top, faturamento_total)
        frases.append(
            f"Os cinco maiores faturamentos somam {_brl(total_top)}, "
            f"equivalentes a {concentracao:.1f}% do total da carteira."
        )

    consultores = resultado.get("porConsultor", [])
    if faturamento_total and consultores:
        destaque = max(consultores, key=lambda item: float(item.get("faturamento", 0) or 0))
        share = _percentual(float(destaque.get("faturamento", 0) or 0), faturamento_total)
        frases.append(
            f"{destaque['categoria']} concentra o maior faturamento entre os consultores, "
            f"com {_brl(float(destaque.get('faturamento', 0) or 0))}, "
            f"{destaque.get('clientes', 0)} clientes ({share:.1f}% do total)."
        )

    servicos = resultado.get("porServico", [])
    if servicos and clientes:
        lider_servico = servicos[0]
        clientes_com_servico = lider_servico.get("clientes", 0)
        share = _percentual(clientes_com_servico, clientes)
        frases.append(
            f"{lider_servico['categoria']} é o serviço mais contratado: presente em "
            f"{clientes_com_servico} clientes ({share:.1f}%)."
        )

    meses = resultado.get("porMes", [])
    if meses:
        maximo_mes = max(item.get("clientes", 0) for item in meses)
        meses_no_maximo = sum(1 for item in meses if item.get("clientes", 0) == maximo_mes)
        frases.append(
            f"As contratações ficaram distribuídas ao longo do tempo: no máximo "
            f"{maximo_mes} por mês, repetido em {meses_no_maximo} "
            f"{'meses' if meses_no_maximo != 1 else 'mês'}."
        )

    invalidas = resumo.get("invalidas", 0) or 0
    recebidas = resumo.get("recebidas", 0) or 0
    if invalidas:
        share = _percentual(invalidas, recebidas)
        frases.append(
            f"{invalidas} de {recebidas} registros ({share:.1f}%) foram rejeitados; "
            "vale revisar as inconsistências antes de usar esses dados em decisões."
        )

    correlacao = resultado.get("correlacaoServicosFaturamento", {}).get("coeficiente")
    if correlacao is not None:
        intensidade = "forte" if abs(correlacao) >= 0.7 else "moderada" if abs(correlacao) >= 0.4 else "fraca"
        direcao = "positiva" if correlacao > 0 else "negativa" if correlacao < 0 else "nula"
        frases.append(
            f"Correlação {intensidade} {direcao} entre a quantidade de serviços e o faturamento "
            f"(r de Pearson = {correlacao:.3f}); correlação indica associação, não causa."
        )

    correcoes = resultado.get("correcoes", {})
    total_correcoes = sum(correcoes.values()) if isinstance(correcoes, dict) else 0
    if total_correcoes:
        detalhes = ", ".join(f"{quantidade} em {campo}" for campo, quantidade in correcoes.items() if quantidade)
        frases.append(f"A padronização ajustou {total_correcoes} valores: {detalhes}.")

    return frases
