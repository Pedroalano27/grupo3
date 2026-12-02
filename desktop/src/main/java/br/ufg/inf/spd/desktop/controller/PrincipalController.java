package br.ufg.inf.spd.desktop.controller;

import br.ufg.inf.spd.desktop.persistencia.BancoDeDados;
import br.ufg.inf.spd.desktop.persistencia.PersistenciaException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

import java.util.Objects;

/**
 * Controller da tela principal ({@code view/principal.fxml}).
 *
 * <p>Por enquanto mostra o diagnóstico do banco, para confirmar que JavaFX, ORMLite e SQLite
 * estão funcionando. As telas de CRUD das entidades entram aqui quando o tema for definido.</p>
 */
public class PrincipalController {

    private final BancoDeDados banco;

    @FXML
    private Label rotuloUrl;

    @FXML
    private Label rotuloVersao;

    @FXML
    private Label rotuloChaves;

    @FXML
    private Label rotuloTabelas;

    @FXML
    private Label rotuloStatus;

    /**
     * Cria o controller com o banco aberto pela {@link br.ufg.inf.spd.desktop.App}.
     *
     * @param banco banco da aplicação
     */
    public PrincipalController(BancoDeDados banco) {
        this.banco = Objects.requireNonNull(banco, "banco");
    }

    @FXML
    private void initialize() {
        atualizar();
    }

    /** Relê o diagnóstico do banco e atualiza os rótulos. */
    @FXML
    void atualizar() {
        try {
            BancoDeDados.Diagnostico d = banco.diagnostico();
            rotuloUrl.setText(d.url());
            rotuloVersao.setText(d.versaoSqlite());
            rotuloChaves.setText(d.chavesEstrangeiras() ? "ligadas" : "DESLIGADAS");
            rotuloTabelas.setText(Long.toString(d.tabelas()));
            rotuloStatus.setText("Banco conectado.");
        } catch (PersistenciaException e) {
            rotuloStatus.setText("Erro: " + e.getMessage());
        }
    }
}
