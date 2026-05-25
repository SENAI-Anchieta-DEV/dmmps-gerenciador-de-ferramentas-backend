package com.example.dmmps_gerenciador_de_ferramentas_backend.domain.exceptions;

import java.util.UUID;

public class FerramentaNaoEncontradaException extends RecursoNaoEncontradoException {
    public FerramentaNaoEncontradaException(UUID id) {
        super(String.format("Nao existe um cadastro de ferramenta com codigo %s", id));
    }

    public FerramentaNaoEncontradaException(String message) {
        super(message);
    }
}
