package br.ufg.inf.spd.desktop;

import br.ufg.inf.spd.comum.redis.PublicacaoEmSegundoPlano;
import br.ufg.inf.spd.desktop.integracao.PublicadorDesktop;
import br.ufg.inf.spd.desktop.modelo.EsquemaDominio;
import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;

/**
 * Ponto de entrada JavaFX da aplicação desktop.
 *
 * <p>Abre o banco SQLite em {@code init()}, carrega a tela principal do FXML e fecha o banco
 * em {@code stop()}. O arquivo do banco vem da propriedade {@code -Dspd.db=...}, da variável
 * {@code SPD_DB} (a mesma que o integrador lê) ou é {@value #ARQUIVO_PADRAO} na pasta atual.</p>
 *
 * <p>Cada gravação das raízes é publicada no Redis depois do commit
 * ({@link PublicadorDesktop}), numa thread própria: com o Redis fora do ar a tela continua
 * funcionando e o aviso vai para o log. {@code -Dspd.publicar=false} desliga a publicação; o
 * endereço do Redis vem de {@code REDIS_URL}.</p>
 *
 * <p>Os controllers são criados por {@link #criarController(Class)}, que entrega o
 * {@link BancoDeDados} a quem tiver um construtor que o receba. Assim nenhum controller abre
 * conexão por conta própria (injeção de dependência simples, sem framework).</p>
 */
public class App extends Application {

    /** Arquivo do banco quando {@code spd.db} não é informado. */
    public static final String ARQUIVO_PADRAO = "spd-desktop.db";

    private static final Logger LOG = LoggerFactory.getLogger(App.class);

    private BancoDeDados banco;
    private PublicacaoEmSegundoPlano publicacao;

    /** Construtor exigido pelo JavaFX. */
    public App() {
    }

    @Override
    public void init() {
        Path arquivo = Path.of(arquivoDoBanco(System.getProperty("spd.db"), System.getenv("SPD_DB")))
                .toAbsolutePath().normalize();
        LOG.info("Banco do desktop: {}", arquivo);
        banco = BancoDeDados.emArquivo(arquivo);
        EsquemaDominio.inicializar(banco);
        if (Boolean.parseBoolean(System.getProperty("spd.publicar", "true"))) {
            publicacao = PublicacaoEmSegundoPlano.noRedis();
            new PublicadorDesktop(banco, publicacao::publicar).registrar();
        } else {
            LOG.info("Publicação no Redis desligada (spd.publicar=false)");
        }
    }

    /**
     * Arquivo do banco: a propriedade, senão a variável de ambiente, senão o padrão.
     *
     * @param propriedade valor de {@code spd.db}, ou {@code null}
     * @param variavel    valor de {@code SPD_DB}, ou {@code null}
     * @return o caminho escolhido
     */
    static String arquivoDoBanco(String propriedade, String variavel) {
        if (propriedade != null && !propriedade.isBlank()) {
            return propriedade;
        }
        return variavel != null && !variavel.isBlank() ? variavel : ARQUIVO_PADRAO;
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
        if (publicacao != null) {
            publicacao.close();
        }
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
