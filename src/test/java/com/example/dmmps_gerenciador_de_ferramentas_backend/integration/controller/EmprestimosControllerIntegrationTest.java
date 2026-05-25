package com.example.dmmps_gerenciador_de_ferramentas_backend.integration.controller;

import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.DevolucaoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.EmprestimoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Emprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Ferramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Usuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.EstadoConservacao;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.PerfilUsuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusEmprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusFerramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.EmprestimoRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.FerramentaRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.UsuarioRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.infrastructure.security.JwtService;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class EmprestimosControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private EmprestimoRepository emprestimoRepository;

    @Autowired
    private FerramentaRepository ferramentaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = port;

        emprestimoRepository.deleteAll();
        ferramentaRepository.deleteAll();
        usuarioRepository.deleteAll();
    }

    @Test
    @DisplayName("Deve realizar check-out via API quando a ferramenta estiver disponivel")
    void deveRealizarCheckOutViaApiQuandoFerramentaEstiverDisponivel() {
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico1@senai.br", "REG-001", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-100", StatusFerramenta.DISPONIVEL));
        String token = gerarToken(tecnico);

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .body(new EmprestimoRequestDTO(ferramenta.getId()))
        .when()
                .post("/emprestimos")
        .then()
                .statusCode(201)
                .header("Location", notNullValue())
                .body("usuarioId", equalTo(tecnico.getId().toString()))
                .body("ferramentaId", equalTo(ferramenta.getId().toString()))
                .body("status", equalTo(StatusEmprestimo.ABERTO.name()))
                .body("dataRetirada", notNullValue())
                .body("dataDevolucao", equalTo(null))
                .body("estadoConservacao", equalTo(null));

        Ferramenta ferramentaAtualizada = ferramentaRepository.findById(ferramenta.getId()).orElseThrow();
        assertEquals(StatusFerramenta.EM_USO, ferramentaAtualizada.getStatus());
        assertEquals(1, emprestimoRepository.findAll().size());
    }

    @Test
    @DisplayName("Deve retornar conflict via API quando a ferramenta estiver indisponivel")
    void deveRetornarConflictViaApiQuandoFerramentaEstiverIndisponivel() {
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico2@senai.br", "REG-002", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-101", StatusFerramenta.EM_USO));
        String token = gerarToken(tecnico);

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .body(new EmprestimoRequestDTO(ferramenta.getId()))
        .when()
                .post("/emprestimos")
        .then()
                .statusCode(409)
                .body("title", equalTo("Ferramenta indisponivel"))
                .body("detail", equalTo(
                        "A ferramenta de código " + ferramenta.getId()
                                + " não está disponível para empréstimo. Motivo: Status atual: EM_USO"
                ));

        assertTrue(emprestimoRepository.findAll().isEmpty());
    }

    @Test
    @DisplayName("Deve buscar emprestimo por id via API")
    void deveBuscarEmprestimoPorIdViaApi() {
        Usuario almoxarife = usuarioRepository.save(criarUsuario("almox1@senai.br", "REG-003", PerfilUsuario.ALMOXARIFE));
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico3@senai.br", "REG-004", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-102", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        given()
                .header("Authorization", "Bearer " + gerarToken(almoxarife))
        .when()
                .get("/emprestimos/{id}", emprestimo.getId())
        .then()
                .statusCode(200)
                .body("id", equalTo(emprestimo.getId().toString()))
                .body("usuarioId", equalTo(tecnico.getId().toString()))
                .body("ferramentaId", equalTo(ferramenta.getId().toString()))
                .body("status", equalTo(StatusEmprestimo.ABERTO.name()))
                .body("dataRetirada", notNullValue());
    }

    @Test
    @DisplayName("Deve listar historico por tecnico via API")
    void deveListarHistoricoPorTecnicoViaApi() {
        Usuario almoxarife = usuarioRepository.save(criarUsuario("almox2@senai.br", "REG-005", PerfilUsuario.ALMOXARIFE));
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico4@senai.br", "REG-006", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-103", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        given()
                .header("Authorization", "Bearer " + gerarToken(almoxarife))
        .when()
                .get("/emprestimos/tecnico/{idUsuario}", tecnico.getId())
        .then()
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].id", equalTo(emprestimo.getId().toString()))
                .body("[0].usuarioId", equalTo(tecnico.getId().toString()));
    }

    @Test
    @DisplayName("Deve listar historico por ferramenta via API")
    void deveListarHistoricoPorFerramentaViaApi() {
        Usuario almoxarife = usuarioRepository.save(criarUsuario("almox3@senai.br", "REG-007", PerfilUsuario.ALMOXARIFE));
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico5@senai.br", "REG-008", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-104", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        given()
                .header("Authorization", "Bearer " + gerarToken(almoxarife))
        .when()
                .get("/emprestimos/ferramenta/{idFerramenta}", ferramenta.getId())
        .then()
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].id", equalTo(emprestimo.getId().toString()))
                .body("[0].ferramentaId", equalTo(ferramenta.getId().toString()));
    }

    @Test
    @DisplayName("Deve registrar devolucao com bom estado via API")
    void deveRegistrarDevolucaoComBomEstadoViaApi() {
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico6@senai.br", "REG-009", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-105", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerarToken(tecnico))
                .body(new DevolucaoRequestDTO(EstadoConservacao.BOM_ESTADO))
        .when()
                .patch("/emprestimos/{id}/devolucao", emprestimo.getId())
        .then()
                .statusCode(200)
                .body("id", equalTo(emprestimo.getId().toString()))
                .body("status", equalTo(StatusEmprestimo.FINALIZADO.name()))
                .body("estadoConservacao", equalTo(EstadoConservacao.BOM_ESTADO.name()))
                .body("dataDevolucao", notNullValue());

        Emprestimo emprestimoAtualizado = emprestimoRepository.findById(emprestimo.getId()).orElseThrow();
        Ferramenta ferramentaAtualizada = ferramentaRepository.findById(ferramenta.getId()).orElseThrow();

        assertEquals(StatusEmprestimo.FINALIZADO, emprestimoAtualizado.getStatusEmprestimo());
        assertNotNull(emprestimoAtualizado.getDataDevolucao());
        assertEquals(StatusFerramenta.DISPONIVEL, ferramentaAtualizada.getStatus());
    }

    @Test
    @DisplayName("Deve registrar devolucao com ferramenta danificada via API")
    void deveRegistrarDevolucaoComFerramentaDanificadaViaApi() {
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico7@senai.br", "REG-010", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-106", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerarToken(tecnico))
                .body(new DevolucaoRequestDTO(EstadoConservacao.DANIFICADA))
        .when()
                .patch("/emprestimos/{id}/devolucao", emprestimo.getId())
        .then()
                .statusCode(200)
                .body("status", equalTo(StatusEmprestimo.FINALIZADO.name()))
                .body("estadoConservacao", equalTo(EstadoConservacao.DANIFICADA.name()))
                .body("dataDevolucao", notNullValue());

        Ferramenta ferramentaAtualizada = ferramentaRepository.findById(ferramenta.getId()).orElseThrow();
        assertEquals(StatusFerramenta.EM_MANUTENCAO, ferramentaAtualizada.getStatus());
    }

    @Test
    @DisplayName("Deve retornar bad request quando o estado de conservacao for invalido")
    void deveRetornarBadRequestQuandoOEstadoDeConservacaoForInvalido() {
        Usuario tecnico = usuarioRepository.save(criarUsuario("tecnico8@senai.br", "REG-011", PerfilUsuario.TECNICO));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-107", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(tecnico, ferramenta, StatusEmprestimo.ABERTO, null, null)
        );

        String payload = """
                { "estadoConservacao": "QUEBRADA" }
                """;

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + gerarToken(tecnico))
                .body(payload)
        .when()
                .patch("/emprestimos/{id}/devolucao", emprestimo.getId())
        .then()
                .statusCode(400);
    }

    private String gerarToken(Usuario usuario) {
        return jwtService.generateToken(usuario);
    }

    private Usuario criarUsuario(String email, String registro, PerfilUsuario perfil) {
        return new Usuario("Usuario Teste", email, "senha123", registro, perfil);
    }

    private Ferramenta criarFerramenta(String codigoPatrimonio, StatusFerramenta status) {
        Ferramenta ferramenta = new Ferramenta(
                "Multimetro",
                "Multimetro Digital",
                "Fluke",
                codigoPatrimonio,
                "Gaveta A"
        );
        ferramenta.setStatus(status);
        return ferramenta;
    }

    private Emprestimo criarEmprestimo(
            Usuario usuario,
            Ferramenta ferramenta,
            StatusEmprestimo statusEmprestimo,
            EstadoConservacao estadoConservacao,
            LocalDateTime dataDevolucao
    ) {
        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setUsuario(usuario);
        emprestimo.setFerramenta(ferramenta);
        emprestimo.setStatusEmprestimo(statusEmprestimo);
        emprestimo.setEstadoConservacao(estadoConservacao);
        emprestimo.setDataDevolucao(dataDevolucao);
        return emprestimo;
    }
}
