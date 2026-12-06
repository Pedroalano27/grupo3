/**
 * Gravação das operações recebidas nos bancos de destino.
 *
 * <p>O integrador grava direto no SQLite (BD1) e no MongoDB (BD2), reaproveitando o mapeamento
 * das próprias aplicações: as entidades ORMLite do desktop e os documentos Spring Data da API.
 * Como grava fora dos processos das aplicações, nenhum ouvinte nem evento de publicação é
 * disparado, e a operação aplicada não volta ao Redis (sem eco).</p>
 *
 * <p>As duas gravações copiam a {@code versao} e as datas da origem e só substituem o que está no
 * destino se a chave ({@code versao}, {@code atualizadoEm}) da operação for mais nova. No empate
 * vence o BD2: o MongoDB exige chave estritamente maior e o SQLite aceita chave igual.</p>
 */
package br.ufg.inf.spd.integrador.destino;
