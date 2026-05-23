package com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto;

import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.EstadoConservacao;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para realizar o check-in (devolução) de uma ferramenta")
public record DevolucaoRequestDTO(

        @Schema(description = "Estado de conservação da ferramenta no momento da devolução",
                example = "BOM_ESTADO", allowableValues = {"BOM_ESTADO", "DANIFICADA"})
        EstadoConservacao estadoConservacao,

        /* =========================================================================
           NOVOS CAMPOS ADICIONADOS PARA COMPLEMENTAR A REGRA DE NEGÓCIO DA REQUISIÇÃO
           =========================================================================
           Motivação: Permitir que o Técnico registre o relato manual da avaria
           diretamente no fluxo atômico de devolução na tela "Em Uso", evitando
           duas requisições paralelas que poderiam gerar conflito ou concorrência no banco.
        */

        @Schema(description = "Título da ocorrência relatada manualmente pelo Técnico (obrigatório se o estado for DANIFICADA)",
                example = "Cabo rachado ou quebrado")
        String tituloOcorrencia, // <-- Adicionado para capturar o título escrito na tela de devolução

        @Schema(description = "Descrição detalhada do problema relatado manualmente pelo Técnico (obrigatório se o estado for DANIFICADA)",
                example = "O equipamento apresentou faíscas durante o uso e o cabo de proteção está rompido.")
        String descricaoOcorrencia // <-- Adicionado para capturar o relato descritivo escrito na tela de devolução
) {}