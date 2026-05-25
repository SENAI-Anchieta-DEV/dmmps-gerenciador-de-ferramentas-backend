package com.example.dmmps_gerenciador_de_ferramentas_backend.integration.repository;

import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Emprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Ferramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Usuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.PerfilUsuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusEmprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusFerramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.EmprestimoRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.FerramentaRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@ActiveProfiles("test")
class EmprestimoRepositoryIntegrationTest {

    @Autowired
    private EmprestimoRepository emprestimoRepository;

    @Autowired
    private FerramentaRepository ferramentaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("Deve persistir emprestimo com data de retirada preenchida automaticamente")
    void devePersistirEmprestimoComDataRetiradaPreenchidaAutomaticamente() {
        Usuario usuario = usuarioRepository.save(criarTecnico("marcus@senai.br", "12345"));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-001", StatusFerramenta.EM_USO));

        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setUsuario(usuario);
        emprestimo.setFerramenta(ferramenta);
        emprestimo.setStatusEmprestimo(StatusEmprestimo.ABERTO);

        Emprestimo salvo = emprestimoRepository.saveAndFlush(emprestimo);

        assertNotNull(salvo.getId());
        assertNotNull(salvo.getDataRetirada());
        assertEquals(StatusEmprestimo.ABERTO, salvo.getStatusEmprestimo());
    }

    @Test
    @DisplayName("Deve buscar emprestimos por usuario")
    void deveBuscarEmprestimosPorUsuario() {
        Usuario usuario = usuarioRepository.save(criarTecnico("ana@senai.br", "54321"));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-002", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(usuario, ferramenta, StatusEmprestimo.ABERTO)
        );

        List<Emprestimo> encontrados = emprestimoRepository.findByUsuarioId(usuario.getId());

        assertEquals(1, encontrados.size());
        assertEquals(emprestimo.getId(), encontrados.getFirst().getId());
    }

    @Test
    @DisplayName("Deve buscar emprestimos por ferramenta")
    void deveBuscarEmprestimosPorFerramenta() {
        Usuario usuario = usuarioRepository.save(criarTecnico("joao@senai.br", "99999"));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-003", StatusFerramenta.EM_USO));
        Emprestimo emprestimo = emprestimoRepository.saveAndFlush(
                criarEmprestimo(usuario, ferramenta, StatusEmprestimo.ABERTO)
        );

        List<Emprestimo> encontrados = emprestimoRepository.findByFerramentaId(ferramenta.getId());

        assertEquals(1, encontrados.size());
        assertEquals(emprestimo.getId(), encontrados.getFirst().getId());
    }

    @Test
    @DisplayName("Deve buscar emprestimo aberto por ferramenta")
    void deveBuscarEmprestimoAbertoPorFerramenta() {
        Usuario usuario = usuarioRepository.save(criarTecnico("carla@senai.br", "88888"));
        Ferramenta ferramenta = ferramentaRepository.save(criarFerramenta("QR-004", StatusFerramenta.EM_USO));
        emprestimoRepository.saveAndFlush(criarEmprestimo(usuario, ferramenta, StatusEmprestimo.ABERTO));

        var encontrado = emprestimoRepository.findByFerramentaIdAndStatusEmprestimo(
                ferramenta.getId(),
                StatusEmprestimo.ABERTO
        );

        assertTrue(encontrado.isPresent());
        assertEquals(ferramenta.getId(), encontrado.get().getFerramenta().getId());
        assertEquals(StatusEmprestimo.ABERTO, encontrado.get().getStatusEmprestimo());
    }

    private Usuario criarTecnico(String email, String registro) {
        return new Usuario("Tecnico Teste", email, "senha123", registro, PerfilUsuario.TECNICO);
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

    private Emprestimo criarEmprestimo(Usuario usuario, Ferramenta ferramenta, StatusEmprestimo statusEmprestimo) {
        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setUsuario(usuario);
        emprestimo.setFerramenta(ferramenta);
        emprestimo.setStatusEmprestimo(statusEmprestimo);
        emprestimo.setDataRetirada(LocalDateTime.now());
        return emprestimo;
    }
}
