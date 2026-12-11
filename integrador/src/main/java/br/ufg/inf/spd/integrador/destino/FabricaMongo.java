package br.ufg.inf.spd.integrador.destino;

import br.ufg.inf.spd.api.modelo.Estacao;
import br.ufg.inf.spd.api.modelo.Evento;
import br.ufg.inf.spd.api.modelo.Investigacao;
import br.ufg.inf.spd.api.modelo.Observacao;
import br.ufg.inf.spd.api.modelo.ObservacaoCamera;
import br.ufg.inf.spd.api.modelo.ObservacaoVisual;
import br.ufg.inf.spd.api.modelo.Pesquisador;
import com.mongodb.client.MongoClient;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.convert.DefaultDbRefResolver;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Monta o acesso do integrador ao MongoDB com o mesmo mapeamento da API, sem subir o contexto
 * Spring da API.
 *
 * <p>Reproduz o que o Spring Boot configura na API: conversões padrão e um contexto de mapeamento
 * que já conhece todos os documentos. As subclasses de {@link Observacao} precisam estar
 * registradas desde o início, para o apelido gravado em {@code _class} ({@code VISUAL} ou
 * {@code CAMERA}) ser reconhecido na leitura. A auditoria fica desligada de propósito: o
 * integrador grava as datas que vieram da origem.</p>
 */
public final class FabricaMongo {

    /** Documentos raiz da API e as subclasses da observação. */
    public static final Set<Class<?>> DOCUMENTOS = Set.of(
            Pesquisador.class, Estacao.class, Evento.class, Investigacao.class,
            Observacao.class, ObservacaoVisual.class, ObservacaoCamera.class);

    private FabricaMongo() {
    }

    /**
     * Cria o {@link MongoTemplate} do integrador.
     *
     * @param cliente cliente do MongoDB, que continua pertencendo a quem chamou
     * @param banco   nome do banco usado pela API
     * @return template com o mapeamento da API e sem criação automática de índices
     */
    public static MongoTemplate criar(MongoClient cliente, String banco) {
        Objects.requireNonNull(cliente, "cliente");
        Objects.requireNonNull(banco, "banco");
        MongoDatabaseFactory fabrica = new SimpleMongoClientDatabaseFactory(cliente, banco);
        MongoCustomConversions conversoes = new MongoCustomConversions(List.of());

        MongoMappingContext contexto = new MongoMappingContext();
        contexto.setInitialEntitySet(DOCUMENTOS);
        contexto.setSimpleTypeHolder(conversoes.getSimpleTypeHolder());
        // os índices são da API, que os cria na partida
        contexto.setAutoIndexCreation(false);
        contexto.afterPropertiesSet();

        MappingMongoConverter conversor = new MappingMongoConverter(new DefaultDbRefResolver(fabrica), contexto);
        conversor.setCustomConversions(conversoes);
        conversor.afterPropertiesSet();
        return new MongoTemplate(fabrica, conversor);
    }
}
