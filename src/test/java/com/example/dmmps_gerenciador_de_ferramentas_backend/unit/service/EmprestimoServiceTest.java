package com.example.dmmps_gerenciador_de_ferramentas_backend.unit.service;

import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.DevolucaoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.EmprestimoRequestDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.dto.EmprestimoResponseDTO;
import com.example.dmmps_gerenciador_de_ferramentas_backend.application.service.EmprestimoService;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Emprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Ferramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Usuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.EstadoConservacao;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.PerfilUsuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusEmprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusFerramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.exceptions.EmprestimoJaFinalizadoException;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.exceptions.EmprestimoNaoEncontradoException;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.exceptions.FerramentaIndisponivelException;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.exceptions.FerramentaNaoEncontradaException;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.EmprestimoRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.FerramentaRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class EmprestimoServiceTest {

    @Mock
    private EmprestimoRepository emprestimoRepository;

    @Mock
    private FerramentaRepository ferramentaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private EmprestimoService service;
    private Usuario tecnicoLogado;
    private Ferramenta ferramenta;
    private Emprestimo emprestimoAberto;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new EmprestimoService(emprestimoRepository, ferramentaRepository, usuarioRepository);

        tecnicoLogado = new Usuario("Marcus", "marcus@senai.br", "senha123", "12345", PerfilUsuario.TECNICO);
        tecnicoLogado.setId(UUID.randomUUID());

        ferramenta = new Ferramenta("Multimetro", "Multimetro Digital", "Fluke", "QR-001", "Gaveta A");
        ferramenta.setId(UUID.randomUUID());
        ferramenta.setStatus(StatusFerramenta.DISPONIVEL);

        emprestimoAberto = criarEmprestimo(
                UUID.randomUUID(),
                tecnicoLogado,
                ferramenta,
                StatusEmprestimo.ABERTO,
                LocalDateTime.of(2026, 5, 25, 10, 0),
                null,
                null
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("Testes de check-out")
    class CheckOutTests {

        @Test
        @DisplayName("Deve realizar check-out quando a ferramenta estiver disponivel e sem emprestimo aberto")
        void deveRealizarCheckOutQuandoFerramentaDisponivelENaoExisteEmprestimoAberto() {
            EmprestimoRequestDTO dto = new EmprestimoRequestDTO(ferramenta.getId());

            when(ferramentaRepository.findById(ferramenta.getId())).thenReturn(Optional.of(ferramenta));
            when(emprestimoRepository.findByFerramentaIdAndStatusEmprestimo(ferramenta.getId(), StatusEmprestimo.ABERTO))
                    .thenReturn(Optional.empty());
            when(emprestimoRepository.save(any(Emprestimo.class))).thenReturn(emprestimoAberto);

            EmprestimoResponseDTO response = service.realizarCheckOut(dto, tecnicoLogado);

            ArgumentCaptor<Emprestimo> emprestimoCaptor = ArgumentCaptor.forClass(Emprestimo.class);

            assertAll(
                    () -> assertNotNull(response),
                    () -> assertEquals(emprestimoAberto.getId(), response.id()),
                    () -> assertEquals(tecnicoLogado.getId(), response.usuarioId()),
                    () -> assertEquals(ferramenta.getId(), response.ferramentaId()),
                    () -> assertEquals(StatusFerramenta.EM_USO, ferramenta.getStatus()),
                    () -> assertNull(response.dataDevolucao()),
                    () -> assertNull(response.estadoConservacao()),
                    () -> assertEquals(StatusEmprestimo.ABERTO.name(), response.status())
            );

            verify(ferramentaRepository, times(1)).save(ferramenta);
            verify(emprestimoRepository, times(1)).save(emprestimoCaptor.capture());
            verify(emprestimoRepository, times(1))
                    .findByFerramentaIdAndStatusEmprestimo(ferramenta.getId(), StatusEmprestimo.ABERTO);

            Emprestimo emprestimoSalvo = emprestimoCaptor.getValue();
            assertAll(
                    () -> assertEquals(ferramenta, emprestimoSalvo.getFerramenta()),
                    () -> assertEquals(tecnicoLogado, emprestimoSalvo.getUsuario()),
                    () -> assertEquals(StatusEmprestimo.ABERTO, emprestimoSalvo.getStatusEmprestimo())
            );
        }

        @Test
        @DisplayName("Deve lancar excecao quando a ferramenta nao for encontrada no check-out")
        void deveLancarExcecaoQuandoFerramentaNaoForEncontradaNoCheckOut() {
            EmprestimoRequestDTO dto = new EmprestimoRequestDTO(ferramenta.getId());

            when(ferramentaRepository.findById(ferramenta.getId())).thenReturn(Optional.empty());

            FerramentaNaoEncontradaException exception = assertThrows(
                    FerramentaNaoEncontradaException.class,
                    () -> service.realizarCheckOut(dto, tecnicoLogado)
            );

            assertEquals(
                    "Nao existe um cadastro de ferramenta com codigo " + ferramenta.getId(),
                    exception.getMessage()
            );
            verify(emprestimoRepository, never()).findByFerramentaIdAndStatusEmprestimo(any(), any());
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }

        @Test
        @DisplayName("Deve lancar excecao quando a ferramenta estiver em uso")
        void deveLancarExcecaoQuandoFerramentaEstiverEmUso() {
            ferramenta.setStatus(StatusFerramenta.EM_USO);
            EmprestimoRequestDTO dto = new EmprestimoRequestDTO(ferramenta.getId());

            when(ferramentaRepository.findById(ferramenta.getId())).thenReturn(Optional.of(ferramenta));

            FerramentaIndisponivelException exception = assertThrows(
                    FerramentaIndisponivelException.class,
                    () -> service.realizarCheckOut(dto, tecnicoLogado)
            );

            assertEquals(
                    "A ferramenta de código " + ferramenta.getId()
                            + " não está disponível para empréstimo. Motivo: Status atual: EM_USO",
                    exception.getMessage()
            );
            verify(emprestimoRepository, never()).findByFerramentaIdAndStatusEmprestimo(any(), any());
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }

        @Test
        @DisplayName("Deve lancar excecao quando a ferramenta estiver em manutencao")
        void deveLancarExcecaoQuandoFerramentaEstiverEmManutencao() {
            ferramenta.setStatus(StatusFerramenta.EM_MANUTENCAO);
            EmprestimoRequestDTO dto = new EmprestimoRequestDTO(ferramenta.getId());

            when(ferramentaRepository.findById(ferramenta.getId())).thenReturn(Optional.of(ferramenta));

            FerramentaIndisponivelException exception = assertThrows(
                    FerramentaIndisponivelException.class,
                    () -> service.realizarCheckOut(dto, tecnicoLogado)
            );

            assertEquals(
                    "A ferramenta de código " + ferramenta.getId()
                            + " não está disponível para empréstimo. Motivo: Status atual: EM_MANUTENCAO",
                    exception.getMessage()
            );
            verify(emprestimoRepository, never()).findByFerramentaIdAndStatusEmprestimo(any(), any());
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }

        @Test
        @DisplayName("Deve lancar excecao quando ja existir emprestimo aberto para a ferramenta")
        void deveLancarExcecaoQuandoJaExistirEmprestimoAbertoParaFerramenta() {
            EmprestimoRequestDTO dto = new EmprestimoRequestDTO(ferramenta.getId());

            when(ferramentaRepository.findById(ferramenta.getId())).thenReturn(Optional.of(ferramenta));
            when(emprestimoRepository.findByFerramentaIdAndStatusEmprestimo(ferramenta.getId(), StatusEmprestimo.ABERTO))
                    .thenReturn(Optional.of(emprestimoAberto));

            FerramentaIndisponivelException exception = assertThrows(
                    FerramentaIndisponivelException.class,
                    () -> service.realizarCheckOut(dto, tecnicoLogado)
            );

            assertEquals(
                    "A ferramenta de código " + ferramenta.getId()
                            + " não está disponível para empréstimo. Motivo: Já existe um empréstimo em aberto para esta ferramenta.",
                    exception.getMessage()
            );
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }
    }

    @Nested
    @DisplayName("Testes de check-in")
    class CheckInTests {

        @Test
        @DisplayName("Deve realizar check-in com bom estado e deixar ferramenta disponivel")
        void deveRealizarCheckInComBomEstadoEDeixarFerramentaDisponivel() {
            DevolucaoRequestDTO dto = new DevolucaoRequestDTO(EstadoConservacao.BOM_ESTADO);

            when(emprestimoRepository.findById(emprestimoAberto.getId())).thenReturn(Optional.of(emprestimoAberto));
            when(emprestimoRepository.save(any(Emprestimo.class))).thenReturn(emprestimoAberto);

            EmprestimoResponseDTO response = service.realizarCheckIn(emprestimoAberto.getId(), dto);

            assertAll(
                    () -> assertNotNull(response),
                    () -> assertEquals(StatusEmprestimo.FINALIZADO, emprestimoAberto.getStatusEmprestimo()),
                    () -> assertEquals(EstadoConservacao.BOM_ESTADO, emprestimoAberto.getEstadoConservacao()),
                    () -> assertNotNull(emprestimoAberto.getDataDevolucao()),
                    () -> assertEquals(StatusFerramenta.DISPONIVEL, ferramenta.getStatus()),
                    () -> assertEquals(EstadoConservacao.BOM_ESTADO.name(), response.estadoConservacao()),
                    () -> assertEquals(StatusEmprestimo.FINALIZADO.name(), response.status())
            );

            verify(ferramentaRepository, times(1)).save(ferramenta);
            verify(emprestimoRepository, times(1)).save(emprestimoAberto);
        }

        @Test
        @DisplayName("Deve realizar check-in com dano e enviar ferramenta para manutencao")
        void deveRealizarCheckInComDanoEEnviarFerramentaParaManutencao() {
            DevolucaoRequestDTO dto = new DevolucaoRequestDTO(EstadoConservacao.DANIFICADA);

            when(emprestimoRepository.findById(emprestimoAberto.getId())).thenReturn(Optional.of(emprestimoAberto));
            when(emprestimoRepository.save(any(Emprestimo.class))).thenReturn(emprestimoAberto);

            EmprestimoResponseDTO response = service.realizarCheckIn(emprestimoAberto.getId(), dto);

            assertAll(
                    () -> assertNotNull(response),
                    () -> assertEquals(StatusEmprestimo.FINALIZADO, emprestimoAberto.getStatusEmprestimo()),
                    () -> assertEquals(EstadoConservacao.DANIFICADA, emprestimoAberto.getEstadoConservacao()),
                    () -> assertNotNull(emprestimoAberto.getDataDevolucao()),
                    () -> assertEquals(StatusFerramenta.EM_MANUTENCAO, ferramenta.getStatus()),
                    () -> assertEquals(EstadoConservacao.DANIFICADA.name(), response.estadoConservacao()),
                    () -> assertEquals(StatusEmprestimo.FINALIZADO.name(), response.status())
            );

            verify(ferramentaRepository, times(1)).save(ferramenta);
            verify(emprestimoRepository, times(1)).save(emprestimoAberto);
        }

        @Test
        @DisplayName("Deve lancar excecao quando o emprestimo nao for encontrado no check-in")
        void deveLancarExcecaoQuandoEmprestimoNaoForEncontradoNoCheckIn() {
            UUID emprestimoId = UUID.randomUUID();
            DevolucaoRequestDTO dto = new DevolucaoRequestDTO(EstadoConservacao.BOM_ESTADO);

            when(emprestimoRepository.findById(emprestimoId)).thenReturn(Optional.empty());

            EmprestimoNaoEncontradoException exception = assertThrows(
                    EmprestimoNaoEncontradoException.class,
                    () -> service.realizarCheckIn(emprestimoId, dto)
            );

            assertEquals("Empréstimo com id " + emprestimoId + " não encontrado.", exception.getMessage());
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }

        @Test
        @DisplayName("Deve lancar excecao quando o emprestimo ja estiver finalizado")
        void deveLancarExcecaoQuandoEmprestimoJaEstiverFinalizado() {
            emprestimoAberto.setStatusEmprestimo(StatusEmprestimo.FINALIZADO);
            DevolucaoRequestDTO dto = new DevolucaoRequestDTO(EstadoConservacao.BOM_ESTADO);

            when(emprestimoRepository.findById(emprestimoAberto.getId())).thenReturn(Optional.of(emprestimoAberto));

            EmprestimoJaFinalizadoException exception = assertThrows(
                    EmprestimoJaFinalizadoException.class,
                    () -> service.realizarCheckIn(emprestimoAberto.getId(), dto)
            );

            assertEquals(
                    "Empréstimo com id " + emprestimoAberto.getId() + " já foi finalizado.",
                    exception.getMessage()
            );
            verify(ferramentaRepository, never()).save(any(Ferramenta.class));
            verify(emprestimoRepository, never()).save(any(Emprestimo.class));
        }
    }

    @Nested
    @DisplayName("Testes de listagem e consulta")
    class ListagemTests {

        @Test
        @DisplayName("Deve buscar emprestimo por id quando existir")
        void deveBuscarEmprestimoPorIdQuandoExistir() {
            when(emprestimoRepository.findById(emprestimoAberto.getId())).thenReturn(Optional.of(emprestimoAberto));

            EmprestimoResponseDTO response = service.buscarPorId(emprestimoAberto.getId());

            assertAll(
                    () -> assertEquals(emprestimoAberto.getId(), response.id()),
                    () -> assertEquals(tecnicoLogado.getId(), response.usuarioId()),
                    () -> assertEquals(ferramenta.getId(), response.ferramentaId()),
                    () -> assertEquals(StatusEmprestimo.ABERTO.name(), response.status())
            );
            verify(emprestimoRepository, times(1)).findById(emprestimoAberto.getId());
        }

        @Test
        @DisplayName("Deve lancar excecao ao buscar emprestimo por id inexistente")
        void deveLancarExcecaoAoBuscarEmprestimoPorIdInexistente() {
            UUID emprestimoId = UUID.randomUUID();
            when(emprestimoRepository.findById(emprestimoId)).thenReturn(Optional.empty());

            EmprestimoNaoEncontradoException exception = assertThrows(
                    EmprestimoNaoEncontradoException.class,
                    () -> service.buscarPorId(emprestimoId)
            );

            assertEquals("Empréstimo com id " + emprestimoId + " não encontrado.", exception.getMessage());
        }

        @Test
        @DisplayName("Deve listar todos os emprestimos")
        void deveListarTodosOsEmprestimos() {
            when(emprestimoRepository.findAll()).thenReturn(List.of(emprestimoAberto));

            List<EmprestimoResponseDTO> response = service.listarTodos();

            assertEquals(1, response.size());
            assertEquals(emprestimoAberto.getId(), response.getFirst().id());
            verify(emprestimoRepository, times(1)).findAll();
        }

        @Test
        @DisplayName("Deve listar emprestimos por tecnico")
        void deveListarEmprestimosPorTecnico() {
            when(emprestimoRepository.findByUsuarioId(tecnicoLogado.getId())).thenReturn(List.of(emprestimoAberto));

            List<EmprestimoResponseDTO> response = service.listarPorTecnico(tecnicoLogado.getId());

            assertEquals(1, response.size());
            assertEquals(tecnicoLogado.getId(), response.getFirst().usuarioId());
            verify(emprestimoRepository, times(1)).findByUsuarioId(tecnicoLogado.getId());
        }

        @Test
        @DisplayName("Deve listar emprestimos por ferramenta")
        void deveListarEmprestimosPorFerramenta() {
            when(emprestimoRepository.findByFerramentaId(ferramenta.getId())).thenReturn(List.of(emprestimoAberto));

            List<EmprestimoResponseDTO> response = service.listarPorFerramenta(ferramenta.getId());

            assertEquals(1, response.size());
            assertEquals(ferramenta.getId(), response.getFirst().ferramentaId());
            verify(emprestimoRepository, times(1)).findByFerramentaId(ferramenta.getId());
        }

        @Test
        @DisplayName("Deve listar emprestimos do usuario autenticado")
        void deveListarEmprestimosDoUsuarioAutenticado() {
            SecurityContextHolder.getContext()
                    .setAuthentication(new TestingAuthenticationToken(tecnicoLogado, null));
            when(emprestimoRepository.findByUsuarioId(tecnicoLogado.getId())).thenReturn(List.of(emprestimoAberto));

            List<EmprestimoResponseDTO> response = service.listarMeus();

            assertEquals(1, response.size());
            assertEquals(tecnicoLogado.getId(), response.getFirst().usuarioId());
            verify(emprestimoRepository, times(1)).findByUsuarioId(eq(tecnicoLogado.getId()));
        }
    }

    private Emprestimo criarEmprestimo(
            UUID id,
            Usuario usuario,
            Ferramenta ferramentaEmprestada,
            StatusEmprestimo status,
            LocalDateTime dataRetirada,
            LocalDateTime dataDevolucao,
            EstadoConservacao estadoConservacao
    ) {
        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setId(id);
        emprestimo.setUsuario(usuario);
        emprestimo.setFerramenta(ferramentaEmprestada);
        emprestimo.setStatusEmprestimo(status);
        emprestimo.setDataRetirada(dataRetirada);
        emprestimo.setDataDevolucao(dataDevolucao);
        emprestimo.setEstadoConservacao(estadoConservacao);
        return emprestimo;
    }
}
