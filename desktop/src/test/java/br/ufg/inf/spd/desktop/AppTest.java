package br.ufg.inf.spd.desktop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("App (sem abrir a janela)")
class AppTest {

    @Test
    @DisplayName("arquivo do banco: -Dspd.db, depois SPD_DB, depois o padrão")
    void arquivoDoBanco() {
        assertThat(App.arquivoDoBanco("a.db", "b.db")).isEqualTo("a.db");
        assertThat(App.arquivoDoBanco(null, "b.db")).isEqualTo("b.db");
        assertThat(App.arquivoDoBanco(" ", "")).isEqualTo(App.ARQUIVO_PADRAO);
    }
}
