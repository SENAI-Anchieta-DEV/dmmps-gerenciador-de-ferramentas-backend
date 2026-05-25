# ToolHub Backend

Backend do sistema ToolHub, responsável por autenticação, controle de usuários, ferramentas, empréstimos, devoluções, ocorrências e integração com dispositivos IoT via MQTT.

O projeto foi construído com Spring Boot e segue uma separação em camadas entre interface HTTP, regras de negócio, domínio e infraestrutura.

## Stack

- Java 21
- Spring Boot 4
- Spring Web MVC
- Spring Data JPA
- Spring Security
- JWT
- Swagger / OpenAPI
- H2 Database para desenvolvimento local
- PostgreSQL para produção
- MQTT via `spring-mqttx-starter`
- Maven
- Docker

## Objetivo do projeto

O backend centraliza as regras do sistema ToolHub:

- autenticar usuários e emitir token JWT
- gerenciar usuários, ferramentas, empréstimos e ocorrências
- controlar o ciclo de retirada e devolução de ferramentas
- atualizar status de ferramentas conforme regras de negócio
- receber eventos de leitura e status via MQTT
- expor documentação interativa da API via Swagger

## Arquitetura

A base do projeto está organizada em quatro blocos principais:

- `interface_ui`: camada HTTP, com controllers REST e tratamento global de exceções
- `application`: services e DTOs
- `domain`: entidades, enums, repositories e exceções de domínio
- `infrastructure`: segurança, configuração do OpenAPI e bootstrap da aplicação

### Controllers

Responsáveis por expor endpoints REST, receber requisições e delegar para os services.

Principais controllers:

- `AuthController`: login e emissão de JWT
- `UsuarioController`: gestão de usuários
- `FerramentaController`: CRUD e atualização de status de ferramentas
- `EmprestimosController`: check-out, check-in e histórico de empréstimos
- `OcorrenciaController`: abertura e atualização de ocorrências
- `TesteController`: teste simples de publicação MQTT

### Services

Os services concentram as regras de negócio do sistema.

Exemplos:

- `AuthService`: autentica usuário e gera token JWT
- `UsuarioService`: valida unicidade, criptografa senha e inativa usuário
- `FerramentaService`: cria, atualiza, remove e altera status de ferramentas
- `EmprestimoService`: controla retirada, devolução e fluxo MQTT de leitura
- `OcorrenciaService`: abre ocorrência e altera status da ferramenta associada

### Repositories

Os repositories usam Spring Data JPA para persistência e consultas derivadas:

- `UsuarioRepository`
- `FerramentaRepository`
- `EmprestimoRepository`
- `OcorrenciaRepository`

### Entidades

O domínio principal hoje está modelado em:

- `Usuario`
- `Ferramenta`
- `Emprestimo`
- `Ocorrencia`

Enums principais:

- `PerfilUsuario`
- `StatusFerramenta`
- `StatusEmprestimo`
- `StatusOcorrencia`
- `EstadoConservacao`
- `TipoEventoMQTT`

### DTOs

Os DTOs evitam expor entidades diretamente na API.

Entradas:

- `LoginRequestDTO`
- `UsuarioRequestDTO`
- `FerramentaRequestDTO`
- `EmprestimoRequestDTO`
- `DevolucaoRequestDTO`
- `OcorrenciaRequestDTO`
- `AtualizacaoStatusOcorrenciaDTO`
- `PayloadMqttDTO`

Saídas:

- `TokenResponseDTO`
- `UsuarioResponseDTO`
- `FerramentaResponseDTO`
- `EmprestimoResponseDTO`
- `OcorrenciaResponseDTO`

## Autenticação e autorização

O projeto usa autenticação stateless com JWT.

Fluxo:

1. O cliente envia `POST /auth/login` com e-mail e senha.
2. O `AuthenticationManager` valida as credenciais.
3. O `AuthService` gera um JWT usando `JwtService`.
4. Nas próximas requisições, o cliente envia `Authorization: Bearer <token>`.
5. O `JwtAuthenticationFilter` valida o token e popula o `SecurityContext`.
6. Os endpoints protegidos usam `@PreAuthorize` para restringir o acesso por perfil.

Perfis atualmente utilizados:

- `ADMIN`
- `ALMOXARIFE`
- `TECNICO`

## Fluxo geral de uma requisição

1. A requisição chega ao controller.
2. O Spring Security processa o filtro JWT.
3. O token é validado e o usuário autenticado é carregado.
4. O `@PreAuthorize` verifica a role necessária.
5. O controller valida o payload e chama o service.
6. O service executa a regra de negócio.
7. O repository consulta ou persiste os dados.
8. O service transforma o resultado em DTO.
9. O controller retorna a resposta HTTP.
10. Em caso de erro, o `GlobalExceptionHandler` responde com `ProblemDetail`.

## Regras de negócio já implementadas

### Empréstimos

- uma ferramenta só pode ser retirada se estiver `DISPONIVEL`
- não pode existir empréstimo aberto simultâneo para a mesma ferramenta
- no check-out, a ferramenta vai para `EM_USO`
- no check-in, o empréstimo é finalizado
- no check-in com estado `DANIFICADA`, a ferramenta vai para `EM_MANUTENCAO`
- no check-in com estado `BOM_ESTADO`, a ferramenta volta para `DISPONIVEL`

### Ocorrências

- ao abrir uma ocorrência, a ferramenta vai para `EM_MANUTENCAO`
- ao marcar uma ocorrência como `RESOLVIDA`, a ferramenta volta para `DISPONIVEL`
- ao marcar uma ocorrência como `DESCARTADA`, a justificativa é obrigatória
- ao descartar uma ocorrência, a ferramenta vai para `DESCARTADA`

### Usuários

- e-mail deve ser único
- registro deve ser único
- senha é armazenada com hash BCrypt
- exclusão lógica é feita pelo campo `ativo`

### Ferramentas

- `codigoPatrimonio` deve ser único
- novas ferramentas nascem com status `DISPONIVEL`
- ferramentas em uso não podem ser removidas
- a entidade usa soft delete com Hibernate

## Integração MQTT

O backend se integra com o broker MQTT usando a dependência `spring-mqttx-starter`.

Publicação:

- `PublicadorService` publica mensagem de teste no tópico `topico/teste`

Assinatura:

- `ferramentas/leitura`: leitura de ferramenta por patrimônio
- `ferramentas/dispositivos/status`: heartbeat de dispositivo
- `ferramentas/erros`: erros reportados por hardware

No fluxo atual, `AssinanteHandler` recebe o payload, desserializa para `PayloadMqttDTO` e delega para `EmprestimoService.processarLeituraIoT`.

## Endpoints principais

### Autenticação

- `POST /auth/login`

### Usuários

- `GET /api/v1/usuarios`
- `GET /api/v1/usuarios/{id}`
- `POST /api/v1/usuarios`
- `PUT /api/v1/usuarios/{id}`
- `DELETE /api/v1/usuarios/{id}`

### Ferramentas

- `GET /ferramentas`
- `GET /ferramentas/{id}`
- `POST /ferramentas`
- `PUT /ferramentas/{id}`
- `PATCH /ferramentas/{id}/status`
- `DELETE /ferramentas/{id}`

### Empréstimos

- `POST /emprestimos`
- `PATCH /emprestimos/{id}/devolucao`
- `GET /emprestimos`
- `GET /emprestimos/{id}`
- `GET /emprestimos/tecnico/{idUsuario}`
- `GET /emprestimos/ferramenta/{idFerramenta}`
- `GET /emprestimos/meus`
- `POST /emprestimos/solicitar/{ferramentaId}`

### Ocorrências

- `GET /ocorrencias`
- `POST /ocorrencias`
- `GET /ocorrencias/{id}`
- `GET /ocorrencias/ferramenta/{idFerramenta}`
- `PATCH /ocorrencias/{id}/status`
- `GET /ocorrencias/minhas`

## Documentação Swagger

Com a aplicação em execução, a documentação fica disponível em:

- `http://localhost:8080/swagger-ui.html`
- `http://localhost:8080/swagger-ui/index.html`

Os schemas e descrições OpenAPI estão configurados em:

- `OpenApiConfig`
- `OpenApiSchemas`

## Perfis de ambiente

### `local`

Perfil ativo por padrão.

Características:

- banco H2 em memória
- console H2 habilitado
- `ddl-auto=update`
- MQTT habilitado

Arquivo:

- `src/main/resources/application-local.properties`

### `test`

Usado para testes automatizados.

Características:

- H2 em memória
- `ddl-auto=create-drop`

Arquivo:

- `src/main/resources/application-test.properties`

### `prod`

Usado em produção na Render.

Características:

- PostgreSQL
- variáveis de ambiente para conexão
- `ddl-auto=update`

Arquivo:

- `src/main/resources/application-prod.properties`

## Como rodar localmente

### Pré-requisitos

- Java 21
- Maven Wrapper do projeto

### Executar a aplicação

No Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS:

```bash
./mvnw spring-boot:run
```

A aplicação sobe com o profile `local` por padrão.

## Como rodar os testes

No Windows:

```powershell
.\mvnw.cmd test
```

No Linux ou macOS:

```bash
./mvnw test
```

## Build do projeto

No Windows:

```powershell
.\mvnw.cmd clean package
```

No Linux ou macOS:

```bash
./mvnw clean package
```

## Docker

O projeto possui `Dockerfile` com build em dois estágios:

- estágio de build com JDK 21
- estágio final com JRE 21

Build da imagem:

```powershell
docker build -t toolhub-backend .
```

Execução:

```powershell
docker run -p 8080:8080 toolhub-backend
```

## Deploy

O repositório possui `render.yaml` para deploy na Render usando:

- serviço web com Docker
- banco PostgreSQL gerenciado
- profile Spring `prod`

Variáveis usadas em produção:

- `DB_HOST`
- `DB_PORT`
- `DB_NAME`
- `DB_USER`
- `DB_PASSWORD`

## Usuário inicial

No bootstrap da aplicação, o projeto garante a existência do usuário:

- e-mail: `admin@toolhub.com`
- senha: `senha123`
- perfil: `ADMIN`

Esse comportamento está em `DatabaseSeeder`.

## Tratamento de erros

O projeto usa `ProblemDetail` com tratamento centralizado em `GlobalExceptionHandler`.

Casos tratados:

- recurso não encontrado
- ferramenta indisponível
- regra de negócio
- validação de campos
- credenciais inválidas
- usuário inativo
- não autenticado
- acesso negado

## Observações importantes

- nem todos os endpoints seguem hoje o prefixo `/api/v1`; atualmente isso está padronizado apenas em usuários
- a documentação de arquitetura do projeto cita MySQL, mas a implementação atual usa H2 localmente e PostgreSQL em produção
- o projeto ainda tem espaço para ampliar testes automatizados
- a validação de dispositivos IoT e endurecimento do fluxo MQTT ainda podem evoluir

## Estrutura resumida

```text
src/main/java/com/example/dmmps_gerenciador_de_ferramentas_backend/
|-- application/
|   |-- dto/
|   `-- service/
|-- domain/
|   |-- entity/
|   |-- enums/
|   |-- exceptions/
|   `-- repository/
|-- infrastructure/
|   |-- config/
|   `-- security/
`-- interface_ui/
    |-- controller/
    `-- exception/
```
