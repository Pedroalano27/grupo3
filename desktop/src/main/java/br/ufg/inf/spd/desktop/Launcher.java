package br.ufg.inf.spd.desktop;

import javafx.application.Application;

/**
 * Inicia a aplicação por uma classe que <em>não</em> estende {@link Application}.
 *
 * <p>Quando o JavaFX está no classpath (e não no module path), rodar diretamente uma
 * subclasse de {@code Application} falha com "JavaFX runtime components are missing". Use
 * esta classe para executar pela IDE ou por um JAR.</p>
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * Inicia a aplicação.
     *
     * @param args argumentos de linha de comando
     */
    public static void main(String[] args) {
        Application.launch(App.class, args);
    }
}
