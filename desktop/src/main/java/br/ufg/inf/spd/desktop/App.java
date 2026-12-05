package br.ufg.inf.spd.desktop;

import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;

/**
 * Ponto de entrada JavaFX da aplicação desktop.
 *
 * <p>Abre o banco SQLite em {@code init()}, carrega a tela principal do FXML e fecha o banco
 * em {@code stop()}. O arquivo do banco é {@value #ARQUIVO_PADRAO} na pasta atual, ou o
 * caminho da propriedade {@code -Dspd.db=...}.</p>
 *
 * <p>Os controllers são criados por {@link #criarController(Class)}, que entrega o
 * {@link BancoDeDados} a quem tiver um construtor que o receba. Assim nenhum controller abre
 * conexão por conta própria (injeção de dependência simples, sem framework).</p>
 */
public class App extends Application {

    /** Arquivo do banco quando {@code spd.db} não é informado. */
    public static final String ARQUIVO_PADRAO = "spd-desktop.db";

    private BancoDeDados banco;

    /** Construtor exigido pelo JavaFX. */
    public App() {
    }

    @Override
    public void init() {
        banco = BancoDeDados.emArquivo(Path.of(System.getProperty("spd.db", ARQUIVO_PADRAO)));
        EsquemaDominio.inicializar(banco);
    }

    @Override
    public void start(Stage palco) throws IOException {
        FXMLLoader carregador = new FXMLLoader(App.class.getResource("view/principal.fxml"));
        carregador.setControllerFactory(this::criarController);
        Parent raiz = carregador.load();

        palco.setTitle("AstroTrace - laboratório");
        palco.setScene(new Scene(raiz, 1180, 720));
        palco.setMinWidth(900);
        palco.setMinHeight(560);
        palco.show();
    }

    @Override
    public void stop() {
        if (banco != null) {
            banco.close();
        }
    }

    /**
     * Cria um controller do FXML, passando o banco se o controller tiver um construtor
     * {@code (BancoDeDados)}; caso contrário usa o construtor sem argumentos.
     *
     * @param tipo classe do controller declarada no FXML
     * @return a instância
     */
    Object criarController(Class<?> tipo) {
        try {
            try {
                return tipo.getConstructor(BancoDeDados.class).newInstance(banco);
            } catch (NoSuchMethodException semBanco) {
                return tipo.getConstructor().newInstance();
            }
        } catch (ReflectiveOperationException e) {
            Throwable causa = e instanceof InvocationTargetException ite ? ite.getCause() : e;
            throw new IllegalStateException("não foi possível criar " + tipo.getName(), causa);
        }
    }

    /**
     * Inicia a aplicação.
     *
     * @param args argumentos de linha de comando
     */
    public static void main(String[] args) {
        launch(args);
    }
}
