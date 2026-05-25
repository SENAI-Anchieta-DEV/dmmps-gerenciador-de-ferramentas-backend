package com.example.dmmps_gerenciador_de_ferramentas_backend.unit.controller;

import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.DevolucaoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.EmprestimoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.EmprestimoResponseDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.service.EmprestimoService;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Usuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.EstadoConservacao;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.PerfilUsuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.interface_ui.controller.EmprestimosController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class EmprestimosControllerTest {

    @Mock
    private EmprestimoService emprestimoService;

    @Mock
    private Authentication authentication;

    private EmprestimosController controller;
    private Usuario tecnicoLogado;
    private EmprestimoResponseDTO responseDTO;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        controller = new EmprestimosController(emprestimoService);

        tecnicoLogado = new Usuario("Marcus", "marcus@senai.br", "senha123", "12345", PerfilUsuario.TECNICO);
        tecnicoLogado.setId(UUID.randomUUID());

        responseDTO = new EmprestimoResponseDTO(
                UUID.randomUUID(),
                tecnicoLogado.getId(),
                tecnicoLogado.getNome(),
                UUID.randomUUID(),
                "Multimetro",
                "QR-001",
                LocalDateTime.of(2026, 5, 25, 10, 0),
                null,
                null,
                "ABERTO"
        );
    }

    @Test
    @DisplayName("Deve realizar check-out e retornar response created com location")
    void deveRealizarCheckOutERetornarCreatedComLocation() {
        EmprestimoRequestDTO dto = new EmprestimoRequestDTO(responseDTO.ferramentaId());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/emprestimos");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(authentication.getPrincipal()).thenReturn(tecnicoLogado);
        when(emprestimoService.realizarCheckOut(dto, tecnicoLogado)).thenReturn(responseDTO);

        var response = controller.realizarCheckOut(dto, authentication);

        assertAll(
                () -> assertEquals(HttpStatus.CREATED, response.getStatusCode()),
                () -> assertEquals(responseDTO, response.getBody()),
                () -> assertNotNull(response.getHeaders().getLocation()),
                () -> assertEquals("/emprestimos/" + responseDTO.id(), response.getHeaders().getLocation().getPath())
        );
        verify(emprestimoService, times(1)).realizarCheckOut(dto, tecnicoLogado);
    }

    @Test
    @DisplayName("Deve realizar check-in e retornar response ok")
    void deveRealizarCheckInERetornarOk() {
        DevolucaoRequestDTO dto = new DevolucaoRequestDTO(EstadoConservacao.BOM_ESTADO);

        when(emprestimoService.realizarCheckIn(responseDTO.id(), dto)).thenReturn(responseDTO);

        var response = controller.realizarCheckIn(responseDTO.id(), dto);

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(responseDTO, response.getBody())
        );
        verify(emprestimoService, times(1)).realizarCheckIn(responseDTO.id(), dto);
    }

    @Test
    @DisplayName("Deve listar todos os emprestimos")
    void deveListarTodosOsEmprestimos() {
        when(emprestimoService.listarTodos()).thenReturn(List.of(responseDTO));

        var response = controller.listarTodos();

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(1, response.getBody().size()),
                () -> assertEquals(responseDTO, response.getBody().getFirst())
        );
        verify(emprestimoService, times(1)).listarTodos();
    }

    @Test
    @DisplayName("Deve buscar emprestimo por id")
    void deveBuscarEmprestimoPorId() {
        when(emprestimoService.buscarPorId(responseDTO.id())).thenReturn(responseDTO);

        var response = controller.buscarPorId(responseDTO.id());

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(responseDTO, response.getBody())
        );
        verify(emprestimoService, times(1)).buscarPorId(responseDTO.id());
    }

    @Test
    @DisplayName("Deve listar emprestimos por tecnico")
    void deveListarEmprestimosPorTecnico() {
        when(emprestimoService.listarPorTecnico(tecnicoLogado.getId())).thenReturn(List.of(responseDTO));

        var response = controller.listarPorTecnico(tecnicoLogado.getId());

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(1, response.getBody().size()),
                () -> assertEquals(responseDTO, response.getBody().getFirst())
        );
        verify(emprestimoService, times(1)).listarPorTecnico(tecnicoLogado.getId());
    }

    @Test
    @DisplayName("Deve listar emprestimos por ferramenta")
    void deveListarEmprestimosPorFerramenta() {
        when(emprestimoService.listarPorFerramenta(responseDTO.ferramentaId())).thenReturn(List.of(responseDTO));

        var response = controller.listarPorFerramenta(responseDTO.ferramentaId());

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(1, response.getBody().size()),
                () -> assertEquals(responseDTO, response.getBody().getFirst())
        );
        verify(emprestimoService, times(1)).listarPorFerramenta(responseDTO.ferramentaId());
    }

    @Test
    @DisplayName("Deve listar emprestimos do usuario autenticado")
    void deveListarEmprestimosDoUsuarioAutenticado() {
        when(authentication.getPrincipal()).thenReturn(tecnicoLogado);
        when(emprestimoService.listarPorTecnico(tecnicoLogado.getId())).thenReturn(List.of(responseDTO));

        var response = controller.listarMeus(authentication);

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertEquals(1, response.getBody().size()),
                () -> assertEquals(responseDTO, response.getBody().getFirst())
        );
        verify(emprestimoService, times(1)).listarPorTecnico(tecnicoLogado.getId());
    }
}
