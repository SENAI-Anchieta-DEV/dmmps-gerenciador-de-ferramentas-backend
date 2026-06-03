package com.example.dmmps_gerenciador_de_ferramentas_backend.infrastructure.config;

import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Emprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Ferramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Ocorrencia;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.entity.Usuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.PerfilUsuario;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusEmprestimo;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusFerramenta;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.enums.StatusOcorrencia;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.EmprestimoRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.FerramentaRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.OcorrenciaRepository;
import com.example.dmmps_gerenciador_de_ferramentas_backend.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final FerramentaRepository ferramentaRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        criarOuAtualizarUsuario(
                "Marcus (Admin)",
                "admin@toolhub.com",
                "REG-001",
                PerfilUsuario.ADMIN
        );

        Usuario tecnico = criarOuAtualizarUsuario(
                "Joao (Tecnico)",
                "tecnico@toolhub.com",
                "REG-002",
                PerfilUsuario.TECNICO
        );

        criarOuAtualizarUsuario(
                "Ana (Almoxarife)",
                "almoxarife@toolhub.com",
                "REG-003",
                PerfilUsuario.ALMOXARIFE
        );

        Ferramenta ferramentaEmprestada = criarOuAtualizarFerramenta(
                "Furadeira de Impacto Bosch GSB 550",
                "Furadeira de impacto 550W para manutencoes gerais.",
                "Bosch",
                "PAT-001",
                "Gaveta A1"
        );

        Ferramenta ferramentaComOcorrencia = criarOuAtualizarFerramenta(
                "Multimetro Digital Minipa ET-1002",
                "Multimetro para medicao de tensao, corrente e continuidade.",
                "Minipa",
                "PAT-002",
                "Gaveta B3"
        );

        criarEmprestimoInicial(tecnico, ferramentaEmprestada);
        criarOcorrenciaInicial(tecnico, ferramentaComOcorrencia);
    }

    private Usuario criarOuAtualizarUsuario(
            String nome,
            String email,
            String registro,
            PerfilUsuario perfil
    ) {
        return usuarioRepository.findByEmail(email)
                .map(usuario -> {
                    usuario.setNome(nome);
                    usuario.setRegistro(registro);
                    usuario.setPerfil(perfil);
                    usuario.setAtivo(true);
                    usuario.setSenha(passwordEncoder.encode("senha123"));
                    return usuarioRepository.save(usuario);
                })
                .orElseGet(() -> usuarioRepository.save(
                        new Usuario(
                                nome,
                                email,
                                passwordEncoder.encode("senha123"),
                                registro,
                                perfil
                        )
                ));
    }

    private Ferramenta criarOuAtualizarFerramenta(
            String nome,
            String descricao,
            String fabricante,
            String codigoPatrimonio,
            String gavetaLocalizacao
    ) {
        return ferramentaRepository.findAll().stream()
                .filter(ferramenta -> codigoPatrimonio.equals(ferramenta.getCodigoPatrimonio()))
                .findFirst()
                .map(ferramenta -> {
                    ferramenta.setNome(nome);
                    ferramenta.setDescricao(descricao);
                    ferramenta.setFabricante(fabricante);
                    ferramenta.setGavetaLocalizacao(gavetaLocalizacao);
                    return ferramentaRepository.save(ferramenta);
                })
                .orElseGet(() -> ferramentaRepository.save(
                        new Ferramenta(nome, descricao, fabricante, codigoPatrimonio, gavetaLocalizacao)
                ));
    }

    private void criarEmprestimoInicial(Usuario tecnico, Ferramenta ferramenta) {
        boolean emprestimoAbertoExiste = emprestimoRepository
                .findByFerramentaIdAndStatusEmprestimo(ferramenta.getId(), StatusEmprestimo.ABERTO)
                .isPresent();

        if (emprestimoAbertoExiste) {
            ferramenta.setStatus(StatusFerramenta.EM_USO);
            ferramentaRepository.save(ferramenta);
            return;
        }

        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setUsuario(tecnico);
        emprestimo.setFerramenta(ferramenta);
        emprestimo.setStatusEmprestimo(StatusEmprestimo.ABERTO);
        emprestimoRepository.save(emprestimo);

        ferramenta.setStatus(StatusFerramenta.EM_USO);
        ferramentaRepository.save(ferramenta);
    }

    private void criarOcorrenciaInicial(Usuario tecnico, Ferramenta ferramenta) {
        boolean ocorrenciaAtivaExiste = ocorrenciaRepository.findByStatusOcorrencia(StatusOcorrencia.EM_MANUTENCAO)
                .stream()
                .anyMatch(ocorrencia -> ferramenta.getId().equals(ocorrencia.getFerramenta().getId()));

        if (!ocorrenciaAtivaExiste) {
            Ocorrencia ocorrencia = new Ocorrencia();
            ocorrencia.setUsuario(tecnico);
            ocorrencia.setFerramenta(ferramenta);
            ocorrencia.setTitulo("Inspecao preventiva necessaria");
            ocorrencia.setDescricao("Ferramenta separada para avaliacao tecnica inicial.");
            ocorrencia.setStatusOcorrencia(StatusOcorrencia.EM_MANUTENCAO);
            ocorrenciaRepository.save(ocorrencia);
        }

        ferramenta.setStatus(StatusFerramenta.EM_MANUTENCAO);
        ferramentaRepository.save(ferramenta);
    }
}
