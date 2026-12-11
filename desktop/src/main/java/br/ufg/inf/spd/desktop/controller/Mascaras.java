package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.desktop.servico.Conversores;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.time.Instant;
import java.time.ZoneId;
import java.util.regex.Pattern;

/**
 * Ajuda a digitar números e datas: barra os caracteres que não servem e, quando o usuário sai do
 * campo, arruma o texto (vírgula nos decimais, segundos nas datas) e avisa se o valor está fora
 * da faixa. É só da tela: quem decide se o valor é aceito continua sendo a
 * {@link br.ufg.inf.spd.desktop.servico.Validacao} do serviço.
 */
final class Mascaras {

    private static final Pattern DECIMAL_PARCIAL = Pattern.compile("[-+]?\\d*[.,]?\\d*");
    private static final Pattern DATA_HORA_PARCIAL = Pattern.compile("[0-9/: ]{0,19}");
    private static final Pattern SO_DATA = Pattern.compile("\\d{2}/\\d{2}/\\d{4}");

    private Mascaras() {
    }

    /**
     * Campo decimal: aceita só sinal, dígitos e um separador, e ao sair troca o ponto por vírgula.
     *
     * @param campo campo de texto
     */
    static void decimal(TextField campo) {
        filtrar(campo, DECIMAL_PARCIAL);
        aoSair(campo, () -> campo.setText(normalizarDecimal(campo.getText())));
    }

    /**
     * Campo decimal com faixa: além de {@link #decimal}, marca o campo se o valor sair da faixa.
     *
     * @param formulario formulário do campo
     * @param nome       nome do campo na validação
     * @param campo      campo de texto
     * @param minimo     menor valor aceito
     * @param maximo     maior valor aceito
     */
    static void decimal(Formulario formulario, String nome, TextField campo, double minimo, double maximo) {
        decimal(campo);
        aoSair(campo, () -> {
            String aviso = avisoDeFaixa(campo.getText(), minimo, maximo);
            if (aviso != null) {
                formulario.marcarErro(nome, aviso);
            }
        });
    }

    /**
     * Campo de data e hora: aceita só dígitos, barra, dois pontos e espaço, e ao sair completa
     * a hora ({@code 25/12/2026} vira {@code 25/12/2026 00:00:00}).
     *
     * @param campo campo de texto
     * @param fuso  fuso do horário digitado
     */
    static void dataHora(TextField campo, ZoneId fuso) {
        filtrar(campo, DATA_HORA_PARCIAL);
        aoSair(campo, () -> campo.setText(normalizarDataHora(campo.getText(), fuso)));
    }

    /**
     * Marca o campo de fim quando ele sai antes do início.
     *
     * @param formulario formulário dos campos
     * @param nomeFim    nome do campo de fim na validação
     * @param inicio     campo de início
     * @param fim        campo de fim
     * @param fuso       fuso do horário digitado
     */
    static void periodo(Formulario formulario, String nomeFim, TextField inicio, TextField fim, ZoneId fuso) {
        Runnable conferir = () -> {
            String aviso = avisoDePeriodo(inicio.getText(), fim.getText(), fuso);
            if (aviso != null) {
                formulario.marcarErro(nomeFim, aviso);
            }
        };
        aoSair(inicio, conferir);
        aoSair(fim, conferir);
    }

    static String normalizarDecimal(String texto) {
        if (Conversores.vazio(texto)) {
            return texto;
        }
        try {
            Double numero = Conversores.decimal(texto);
            return Conversores.decimal(numero);
        } catch (IllegalArgumentException invalido) {
            return texto;
        }
    }

    static String normalizarDataHora(String texto, ZoneId fuso) {
        if (Conversores.vazio(texto)) {
            return texto;
        }
        String limpo = texto.strip();
        if (SO_DATA.matcher(limpo).matches()) {
            limpo += " 00:00:00";
        }
        try {
            return Conversores.instante(Conversores.instante(limpo, fuso), fuso);
        } catch (IllegalArgumentException invalido) {
            return texto;
        }
    }

    /**
     * @param texto  texto digitado
     * @param minimo menor valor aceito
     * @param maximo maior valor aceito
     * @return a mensagem, ou {@code null} se vazio, ainda não for um número ou estiver na faixa
     */
    static String avisoDeFaixa(String texto, double minimo, double maximo) {
        if (Conversores.vazio(texto)) {
            return null;
        }
        try {
            double valor = Conversores.decimal(texto);
            if (valor < minimo || valor > maximo) {
                return "deve ficar entre " + Conversores.decimal(minimo) + " e " + Conversores.decimal(maximo);
            }
        } catch (IllegalArgumentException invalido) {
            return null;
        }
        return null;
    }

    /**
     * @param inicio texto do início
     * @param fim    texto do fim
     * @param fuso   fuso do horário digitado
     * @return a mensagem, ou {@code null} se algum estiver vazio ou inválido, ou se o fim não for anterior
     */
    static String avisoDePeriodo(String inicio, String fim, ZoneId fuso) {
        if (Conversores.vazio(inicio) || Conversores.vazio(fim)) {
            return null;
        }
        try {
            Instant comeco = Conversores.instante(normalizarDataHora(inicio, fuso), fuso);
            Instant termino = Conversores.instante(normalizarDataHora(fim, fuso), fuso);
            return termino.isBefore(comeco) ? "não pode ser anterior ao início" : null;
        } catch (IllegalArgumentException invalido) {
            return null;
        }
    }

    private static void filtrar(TextField campo, Pattern permitido) {
        campo.setTextFormatter(new TextFormatter<String>(
                mudanca -> permitido.matcher(mudanca.getControlNewText()).matches() ? mudanca : null));
    }

    private static void aoSair(TextField campo, Runnable acao) {
        campo.focusedProperty().addListener((observado, tinha, tem) -> {
            if (!tem) {
                acao.run();
            }
        });
    }
}
