package br.ufg.inf.spd.desktop.servico;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Acumula os erros de um formulário, campo a campo, antes de gravar.
 *
 * <p>As mesmas regras que a API verifica com Bean Validation, para que os dois bancos aceitem
 * os mesmos dados. A tela usa a mesma instância em duas etapas: primeiro converte o texto dos
 * campos ({@link #decimal}, {@link #instante}...), depois o serviço confere as regras do
 * domínio. Cada campo guarda só o primeiro erro.</p>
 * <pre>{@code
 * Validacao v = new Validacao();
 * double lat = v.decimalObrigatorio("latitude", campoLatitude.getText());
 * servico.salvar(estacao, v);   // acrescenta as regras e lança ValidacaoException se houver erro
 * }</pre>
 */
public class Validacao {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern HTTP = Pattern.compile("^https?://\\S+$");

    private final Map<String, String> erros = new LinkedHashMap<>();
    private final ZoneId fuso;

    /** Validação no fuso do sistema. */
    public Validacao() {
        this(ZoneId.systemDefault());
    }

    /**
     * Validação num fuso definido (usado nos testes).
     *
     * @param fuso fuso das datas digitadas
     */
    public Validacao(ZoneId fuso) {
        this.fuso = fuso;
    }

    /**
     * Registra um erro, se o campo ainda não tiver outro.
     *
     * @param campo    nome do campo
     * @param mensagem mensagem para o usuário
     */
    public void erro(String campo, String mensagem) {
        erros.putIfAbsent(campo, mensagem);
    }

    /**
     * @return erros por campo, na ordem em que apareceram
     */
    public Map<String, String> erros() {
        return Collections.unmodifiableMap(erros);
    }

    /** @return se não há nenhum erro */
    public boolean valido() {
        return erros.isEmpty();
    }

    /**
     * Lança a exceção se houver erros.
     *
     * @throws ValidacaoException com todos os erros
     */
    public void lancarSeHouver() {
        if (!erros.isEmpty()) {
            throw new ValidacaoException(erros);
        }
    }

    // ---------- conversão do texto dos campos ----------

    /**
     * Converte um decimal opcional, aceitando vírgula ou ponto.
     *
     * @param campo nome do campo
     * @param texto texto digitado
     * @return o número, ou {@code null} se vazio ou inválido (o erro fica registrado)
     */
    public Double decimal(String campo, String texto) {
        if (Conversores.vazio(texto)) {
            return null;
        }
        try {
            return Conversores.decimal(texto);
        } catch (IllegalArgumentException e) {
            erro(campo, "número inválido");
            return null;
        }
    }

    /**
     * Converte um decimal obrigatório.
     *
     * @param campo nome do campo
     * @param texto texto digitado
     * @return o número, ou 0 se vazio ou inválido (o erro fica registrado)
     */
    public double decimalObrigatorio(String campo, String texto) {
        if (Conversores.vazio(texto)) {
            erro(campo, "obrigatório");
            return 0;
        }
        Double valor = decimal(campo, texto);
        return valor == null ? 0 : valor;
    }

    /**
     * Converte um inteiro opcional.
     *
     * @param campo nome do campo
     * @param texto texto digitado
     * @return o número, ou {@code null} se vazio ou inválido (o erro fica registrado)
     */
    public Integer inteiro(String campo, String texto) {
        if (Conversores.vazio(texto)) {
            return null;
        }
        try {
            return Integer.valueOf(texto.strip());
        } catch (NumberFormatException e) {
            erro(campo, "número inteiro inválido");
            return null;
        }
    }

    /**
     * Converte data e hora no formato {@value Conversores#FORMATO_DATA_HORA}.
     *
     * @param campo nome do campo
     * @param texto texto digitado
     * @return o instante, ou {@code null} se vazio ou inválido (o erro fica registrado)
     */
    public Instant instante(String campo, String texto) {
        if (Conversores.vazio(texto)) {
            return null;
        }
        try {
            return Conversores.instante(texto, fuso);
        } catch (IllegalArgumentException e) {
            erro(campo, "use o formato " + Conversores.FORMATO_DATA_HORA);
            return null;
        }
    }

    // ---------- regras ----------

    /**
     * Texto obrigatório com tamanho máximo.
     *
     * @param campo  nome do campo
     * @param valor  valor
     * @param maximo número máximo de caracteres
     */
    public void texto(String campo, String valor, int maximo) {
        if (valor == null || valor.isBlank()) {
            erro(campo, "obrigatório");
        } else {
            tamanho(campo, valor, maximo);
        }
    }

    /**
     * Tamanho máximo de um texto opcional.
     *
     * @param campo  nome do campo
     * @param valor  valor, possivelmente nulo
     * @param maximo número máximo de caracteres
     */
    public void tamanho(String campo, String valor, int maximo) {
        if (valor != null && valor.length() > maximo) {
            erro(campo, "no máximo " + maximo + " caracteres");
        }
    }

    /**
     * Valor obrigatório (escolha de lista, data).
     *
     * @param campo nome do campo
     * @param valor valor
     */
    public void obrigatorio(String campo, Object valor) {
        if (valor == null) {
            erro(campo, "obrigatório");
        }
    }

    /**
     * Número dentro da faixa, quando informado.
     *
     * @param campo  nome do campo
     * @param valor  valor, possivelmente nulo
     * @param minimo menor valor aceito
     * @param maximo maior valor aceito
     */
    public void faixa(String campo, Double valor, double minimo, double maximo) {
        if (valor != null && (valor.isNaN() || valor < minimo || valor > maximo)) {
            erro(campo, "deve ficar entre " + simples(minimo) + " e " + simples(maximo));
        }
    }

    /**
     * Número positivo, quando informado.
     *
     * @param campo nome do campo
     * @param valor valor, possivelmente nulo
     */
    public void positivo(String campo, Number valor) {
        if (valor != null && valor.doubleValue() <= 0) {
            erro(campo, "deve ser maior que 0");
        }
    }

    /**
     * Endereço de e-mail obrigatório.
     *
     * @param campo nome do campo
     * @param valor valor
     */
    public void email(String campo, String valor) {
        texto(campo, valor, 254);
        if (valor != null && !valor.isBlank() && !EMAIL.matcher(valor.strip()).matches()) {
            erro(campo, "e-mail inválido");
        }
    }

    /**
     * Endereço http ou https obrigatório.
     *
     * @param campo  nome do campo
     * @param valor  valor
     * @param maximo número máximo de caracteres
     */
    public void enderecoWeb(String campo, String valor, int maximo) {
        texto(campo, valor, maximo);
        if (valor != null && !valor.isBlank() && !HTTP.matcher(valor).matches()) {
            erro(campo, "deve ser um endereço http ou https");
        }
    }

    private static String simples(double numero) {
        return BigDecimal.valueOf(numero).stripTrailingZeros().toPlainString();
    }
}
