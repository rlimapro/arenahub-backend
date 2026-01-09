# ArenaHub - Backend API (Spring Boot)

Este repositório contém a lógica de negócio central do ArenaHub. O backend foi projetado seguindo os princípios de uma arquitetura Stateless, funcionando como um Resource Server que valida identidades via Firebase Admin SDK.

## 🛠 Arquitetura de Segurança e Integração

A segurança da API não gerencia senhas ou estados de sessão. Em vez disso, ela valida tokens JWT (JSON Web Tokens) emitidos pelo Firebase e extrai informações de autorização diretamente dos claims do token.

## 🔐 Detalhamento da Implementação

### 1. Inicialização do SDK Administrativo

O arquivo `FirebaseConfig.java` é o ponto de entrada da integração. Ele utiliza o arquivo de credenciais da conta de serviço (`firebase-service-account.json`) para dar ao backend autoridade para interagir com o projeto Firebase.

```java
@Configuration
public class FirebaseConfig {

    @PostConstruct
    public void initialize() {
        try {
            FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(
                    new ClassPathResource("firebase-service-account.json").getInputStream()))
                .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }
        } catch (IOException e) {
            throw new RuntimeException("Erro ao inicializar Firebase Admin SDK", e);
        }
    }
}
```

### 2. Filtro de Autenticação JWT (Interceptação)

O `JwtAuthenticationFilter` é o componente mais crítico da integração. Ele intercepta cada requisição HTTP e realiza a validação de "baixo nível" do token recebido.

**Fluxo de Validação:**

1. **Extração**: Obtém o token do header Authorization (Bearer).
2. **Verificação**: Utiliza `FirebaseAuth.getInstance().verifyIdToken(token)` para validar a assinatura criptográfica e a expiração junto ao Google.
3. **Extração de Claims**: Recupera os campos customizados (role e userId) injetados pela nossa Cloud Function no momento do cadastro.
4. **Contexto de Segurança**: Converte o token em um objeto `CustomUserDetails` e o injeta no `SecurityContextHolder` do Spring.

```java
// Trecho do doFilterInternal em JwtAuthenticationFilter
String token = authHeader.substring(7);

// Validação matemática e temporal do token via SDK do Google
FirebaseToken decodedToken = FirebaseAuth.getInstance().verifyIdToken(token);

// Recuperação dos metadados de negócio (injetados na criação do perfil)
String roleStr = (String) decodedToken.getClaims().get("role");
String userIdStr = (String) decodedToken.getClaims().get("userId");

if (roleStr != null && userIdStr != null) {
    Role role = Role.valueOf(roleStr);
    UUID userId = UUID.fromString(userIdStr);

    // Criação da identidade do usuário para o ecossistema Spring
    CustomUserDetails userDetails = new CustomUserDetails(..., userId, role);
    
    UsernamePasswordAuthenticationToken authToken = 
        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    
    SecurityContextHolder.getContext().setAuthentication(authToken);
}
```

### 3. Configuração do Spring Security

O `SecurityConfig.java` define as políticas de acesso e integra o filtro customizado na cadeia de segurança do Spring.

- **Stateless**: A política de sessão é definida como STATELESS, garantindo que o servidor não armazene informações de usuário entre requisições.
- **RBAC (Role-Based Access Control)**: Define quais perfis (ATLETA ou ARENA) podem acessar quais rotas.
- **CORS**: Configurado para permitir requisições apenas das origens confiáveis (Frontend na Vercel e Localhost).

```java
// Configuração da cadeia de filtros
http
    .csrf(csrf -> csrf.disable())
    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
    .authorizeHttpRequests(auth -> auth
        // Rotas públicas (Cadastro, Swagger, Webhooks)
        .requestMatchers(HttpMethod.POST, "/api/v1/atletas", "/api/v1/arenas").permitAll()
        // Rotas protegidas por Função (Role)
        .requestMatchers("/api/v1/agendamentos/**").hasRole("ATLETA")
        .requestMatchers("/api/v1/arenas/**").hasRole("ARENA")
        .anyRequest().authenticated()
    )
    // Injeção do filtro do Firebase antes do filtro padrão de Username/Password
    .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
```

## 🔄 Fluxo de Dados no Backend

1. **Recepção**: A API recebe uma requisição REST.
2. **Filtro**: O `JwtAuthenticationFilter` valida o Token. Se inválido, lança `InvalidTokenException` (401).
3. **Autorização**: O Spring Security verifica se a role extraída do token tem permissão para o endpoint solicitado.
4. **Negócio**: O Controller recebe o `userId` via `@AuthenticationPrincipal` e realiza operações no PostgreSQL.
