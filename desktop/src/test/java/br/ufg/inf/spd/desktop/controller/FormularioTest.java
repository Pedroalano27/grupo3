package br.ufg.inf.spd.desktop.controller;

import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FormularioTest {

    @BeforeAll
    static void iniciarJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException jaIniciado) {
            // Toolkit já iniciado por outro teste.
        }
    }

    @Test
    void mostraMensagemAoLadoDoCampoComErro() {
        GridPane grade = new GridPane();
        Formulario formulario = new Formulario(grade);
        TextField codigo = formulario.texto("codigo", "Código");

        formulario.marcarErros(Map.of("codigo", "obrigatório"));

        assertThat(codigo.getStyle()).contains("#c62828");
        assertThat(codigo.getTooltip()).isNotNull();
        assertThat(codigo.getTooltip().getText()).isEqualTo("obrigatório");
        assertThat(formulario.mensagemErro("codigo").getText()).isEqualTo("obrigatório");
        assertThat(formulario.mensagemErro("codigo").isVisible()).isTrue();
    }

    @Test
    void removeErroDoCampoAoCorrigir() {
        GridPane grade = new GridPane();
        Formulario formulario = new Formulario(grade);
        TextField codigo = formulario.texto("codigo", "Código");
        formulario.marcarErros(Map.of("codigo", "obrigatório"));

        codigo.setText("AT-2026-0001");

        assertThat(codigo.getStyle()).isEmpty();
        assertThat(codigo.getTooltip()).isNull();
        assertThat(formulario.mensagemErro("codigo").getText()).isEmpty();
        assertThat(formulario.mensagemErro("codigo").isVisible()).isFalse();
    }

    @Test
    void instantaneoMudaQuandoUmCampoMuda() {
        Formulario formulario = new Formulario(new GridPane());
        TextField codigo = formulario.texto("codigo", "Código");
        String antes = formulario.instantaneo();

        codigo.setText("AT-1");

        assertThat(formulario.instantaneo()).isNotEqualTo(antes);
        codigo.clear();
        assertThat(formulario.instantaneo()).isEqualTo(antes);
    }

    @Test
    void marcaSoUmCampoSemLimparOsOutros() {
        Formulario formulario = new Formulario(new GridPane());
        TextField codigo = formulario.texto("codigo", "Código");
        TextField nome = formulario.texto("nome", "Nome");

        formulario.marcarErro("codigo", "obrigatório");
        formulario.marcarErro("nome", "muito longo");

        assertThat(codigo.getStyle()).contains("#c62828");
        assertThat(nome.getStyle()).contains("#c62828");
        assertThat(formulario.mensagemErro("nome").getText()).isEqualTo("muito longo");
    }
}
