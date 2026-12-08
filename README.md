# Viajá API

A API do Viajá é o servidor do app Android. Ela responde às buscas no catálogo de destinos, autentica quem entra no app e guarda os lugares salvos e os roteiros de cada conta. [Repositório do app Android](https://github.com/ProjetoIntegrador-4Semestre/ViaJa).

O servidor usa Java e Spring Boot. Os dados são acessados via Spring Data JPA e ficam em H2 em arquivo por padrão, sem cidades, lugares ou contas demonstrativas automáticas. Para uma instância de demonstração isolada, habilite explicitamente `VIAJA_SEED_ENABLED=true` e `VIAJA_LOCALS_PROVIDER=mock`. Esses dados não representam consultas reais ao Google.

Os lugares usam um modelo comum para qualquer origem de dados. Por padrão, o modo `auto` exige Google Places e informa indisponibilidade quando a chave está ausente. Defina `VIAJA_LOCALS_PROVIDER=mock` para forçar a demo ou `VIAJA_LOCALS_PROVIDER=google` para exigir Google Places.

## Recursos usados pelo app

| Recurso | Rotas principais |
| --- | --- |
| Cadastro e login | `POST /auth/signup` e `POST /auth/login` |
| Conta e preferências | `GET/PUT/DELETE /account/profile` |
| Cidades e lugares | `GET /cities`, `GET /places/search?q=...`, `GET /places/{id}` e `/discovery` |
| Google Maps pelo servidor | `GET /places/nearby`, `/places/photos`, `/maps/geocode`, `/maps/reverse-geocode` e `POST /maps/routes` |
| Lugares salvos | `/users/{userId}/saved-locals` |
| Viagens, roteiro e notas | `/trips`, `/trips/{tripId}/itinerary`, `/trips/{tripId}/notes` e `/trip-memos` |
| Gastos e comprovantes | `/trips/{tripId}/expenses` |
| Checklist | `/trips/{tripId}/checklist` |
| Vi assistente | `/ai/quota`, `/ai/sessions` e streaming em `/messages/stream` |
| Mapa, clima e portabilidade | `/trips/{tripId}/map`, `/weather`, `/export` e `/offline` |
| Recuperação e Google Login | `/auth/recovery`, `/auth/reset` e `/auth/google` |
| Assinatura em ambiente de testes | `/billing/stripe` |

O app usa o JWT devolvido no cabeçalho `Authorization` do login para acessar dados privados. Conta, lugares salvos, viagens, paradas e notas são vinculados ao usuário autenticado. A lista de paradas de uma viagem fica em `GET /trip-locals/trip/{tripId}`. Para atualizar o horário e a conclusão de uma parada, use `PUT /trip-locals/{tripId}/{localId}/schedule`, com `scheduledTime` no formato `HH:mm` e `completed` como booleano. Para limpar o horário, envie `null` em `scheduledTime` ou omita esse campo.

O catálogo também oferece `GET /places/nearby?lat=...&lng=...&radius=...&type=...`. Resultados com foto informam `photoName`; a mídia correspondente fica em `GET /places/photos?name=...`, que resolve a foto sem enviar a chave do Google ao cliente.

Quando uma pessoa salva um resultado externo ou o adiciona ao roteiro, o app chama `POST /places/import`. A operação é autenticada e idempotente por `source` e `sourceId`: ela reutiliza o lugar interno quando já existe, evitando duplicatas.

As rotas começam diretamente pelo nome do recurso. Coleções como cidades, viagens e lugares salvos usam HAL, com os itens em `_embedded`. A busca de lugares e a lista de paradas retornam listas JSON simples. Nos resultados da busca e no detalhe de um lugar, o preço é informado em centavos.

## Como rodar localmente

Com JDK 17 ou superior, execute na raiz do repositório:

```sh
./mvnw verify
export VIAJA_JWT_SECRET="uma-chave-aleatoria-com-ao-menos-32-bytes"
java -jar target/api-viaja-0.0.1-SNAPSHOT.jar --server.port=18080
```

O primeiro comando compila, testa e empacota o projeto. O segundo inicia a API na porta 18080, usada também nas instruções do app e no script de verificação. Sem o argumento `--server.port`, a API usa a porta 8080. No perfil padrão, os dados locais são preservados em `data/viaja`. No Render, configure um disco durável e `VIAJA_DATABASE_URL` apontando para ele; arquivos no disco efêmero não sobrevivem a uma nova implantação. O perfil `stripe-sandbox` também aceita essa variável. `ddl-auto=update` não substitui backup e revisão de migração de um banco existente.

`GET /health` é público e devolve apenas o estado básico do processo para verificações da hospedagem. O console H2 e o log de SQL ficam desligados por padrão; habilite-os localmente com `VIAJA_H2_CONSOLE_ENABLED=true` e `VIAJA_SHOW_SQL=true` quando precisar diagnosticar o banco.

Use uma chave JWT aleatória diferente em cada ambiente e guarde-a fora do repositório.

As operações públicas de acesso são protegidas por fluxo, sem limitar o restante da API. Login, cadastro, recuperação, redefinição e início do login Google têm janelas independentes por endereço de cliente. Falhas de login também são contadas pelo e-mail normalizado, e pedidos de recuperação pelo destinatário, impedindo que a troca de endereço contorne a proteção. O polling do resultado do login Google não consome tentativas. Uma resposta `429` inclui `Retry-After`, permitindo que o app informe o tempo de espera. Os limites podem ser ajustados com `VIAJA_AUTH_REQUESTS_PER_MINUTE`, `VIAJA_LOGIN_FAILURES_PER_15_MINUTES` e `VIAJA_RECOVERY_REQUESTS_PER_HOUR`.

Em uma implantação atrás de um proxy controlado, configure `VIAJA_FORWARD_HEADERS_STRATEGY=NATIVE`. O Spring e o servidor passam a normalizar o endereço remoto usando os cabeçalhos encaminhados pela plataforma. Mantenha o valor padrão `NONE` quando a API receber tráfego diretamente; o proxy de borda deve remover cabeçalhos encaminhados enviados pelo cliente antes de criar os próprios.

A API trata repetições no domínio em vez de guardar respostas HTTP em memória. Importação de lugares usa `source` e `sourceId`; a criação de viagem usa `clientRequestId`; notas, memos e mensagens usam identificadores de requisição; roteiro, despesas e checklist usam estado esperado, versão ou UUID; webhooks do Stripe usam o ID do evento. Essas garantias sobrevivem ao reinício quando o perfil persistente está ativo e evitam exigir um cabeçalho HTTP especial do Android.

A API não habilita CORS globalmente porque o cliente oficial é nativo e o Swagger é servido na mesma origem. Erros controlados usam `application/problem+json`. A exclusão de conta exige a senha atual nas contas locais e remove, na mesma transação, viagens, planejamento, salvos, avaliações, conversas e vínculos da conta.

Com o servidor em execução, abra [Swagger UI](http://localhost:18080/swagger-ui/index.html) para explorar as rotas ou consulte o [documento OpenAPI](http://localhost:18080/v3/api-docs). Em uma instância isolada com seed explicitamente habilitado, teste o login demonstrativo:

```sh
curl -i http://localhost:18080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"rafael@email.com","senha":"senha123"}'
```

Use o valor completo `Bearer ...` retornado em `Authorization` para chamar as rotas privadas.

## Vi, preferências e roteiros

O perfil guarda os interesses escolhidos e um nível de 0 a 100 entre turismo e trabalho. A Vi recebe esse nível, os interesses, a duração, o orçamento, o catálogo da cidade e o roteiro atual. Conversas comuns apenas respondem; pedidos de planejamento devolvem uma proposta estruturada que só altera o roteiro depois da aprovação no app.

Para habilitar respostas reais, configure chave e modelo do mesmo provedor. Modelos com prefixo `gemini-` usam a API nativa Gemini (`generateContent` e `streamGenerateContent`); os demais usam OpenAI Responses:

```sh
export VIAJA_AI_KEY="sua-chave"
export VIAJA_AI_MODEL="seu-modelo"
```

Sem essas duas variáveis, as rotas continuam disponíveis, mas a cota informa que o provedor está indisponível. Se o provedor falhar, a Vi informa indisponibilidade e permite tentar novamente; não produz respostas ou roteiros demonstrativos. A API valida os lugares, dias, horários e formato da proposta antes de permitir a aplicação. Repetir a mesma requisição não duplica mensagens nem paradas.

O Android envia mensagens para `POST /ai/sessions/{id}/messages/stream`. A resposta usa Server-Sent Events: `ready` confirma o pedido, `delta` entrega texto incremental e `complete` traz o turno canônico já validado e persistido. Se a conexão cair, repetir o mesmo `requestId` recupera o resultado sem consumir a solicitação duas vezes.

O roteiro completo é salvo de forma atômica e detecta edições concorrentes. Gastos usam centavos inteiros, categorias, reembolso e comprovantes privados em PDF, PNG ou JPEG. O checklist aceita criação, conclusão, edição e exclusão de itens. Exportação completa e pacote offline respeitam as permissões da conta.

## Recuperação e login Google

O envio de recuperação usa o Resend. Configure remetente e chave:

```sh
export VIAJA_MAIL_KEY="sua-chave"
export VIAJA_MAIL_FROM="Viajá <acesso@seu-dominio>"
```

O login Google usa Authorization Code, PKCE, state e nonce. A URL de retorno precisa ser HTTPS e estar cadastrada no cliente OAuth:

```sh
export VIAJA_GOOGLE_CLIENT_ID="seu-client-id"
export VIAJA_GOOGLE_CLIENT_SECRET="seu-client-secret"
export VIAJA_GOOGLE_REDIRECT_URI="https://api.seu-dominio/auth/google/callback"
```

## Google Places

Ative Places API (New), Routes API e Geocoding API v4 em um projeto Google Cloud com faturamento e configure uma chave exclusiva para o servidor, restrita a essas APIs e aos endereços IP da implantação. Não reutilize essa chave no Android.

```sh
export GOOGLE_MAPS_SERVER_API_KEY="sua-chave-de-servidor"
export VIAJA_LOCALS_PROVIDER="google"
./mvnw spring-boot:run
```

A tela Explorar consulta `/discovery/options` para descobrir a fonte e os filtros. Em modo Google, `/discovery/places` usa Text Search com categoria, avaliação mínima e faixa de preço. Envie o `nextPageToken` retornado como `pageToken` na próxima página, mantendo os filtros. O teto em reais fica disponível na demo. Uma falha do Google aparece como erro da busca. As rotas que dependem diretamente do Google respondem com HTTP 503 enquanto a chave de servidor não estiver configurada. Text Search, Nearby Search, detalhes e fotos usam máscaras de campos explícitas; campos mais caros só devem ser adicionados quando a experiência realmente precisar deles.

Rotas ficam em `POST /maps/routes`; geocodificação direta e reversa ficam em `GET /maps/geocode` e `GET /maps/reverse-geocode`. Esses contratos devolvem apenas os dados necessários ao app e mantêm a credencial do Google no servidor.

Para verificar o catálogo, o login e os fluxos de salvos, viagens e paradas, rode `python3 scripts/smoke_test.py` com uma instância local recém-iniciada. O script depende dos dados iniciais e cria e remove registros de demonstração. Use `--base-url` para apontar para outra instância de teste.

## Assinaturas no Stripe Sandbox

O Android abre o pagamento e o portal de assinaturas no navegador. A API recebe os eventos do Stripe, confere o pagamento e informa ao app se o Premium está ativo.

Para testar, use um Payment Link mensal de teste e habilite o Customer Portal no mesmo sandbox. Na API, configure `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PAYMENT_LINK_ID`, `STRIPE_PRICE_ID` e `STRIPE_RETURN_URL`. A URL de retorno deve ser pública, usar HTTPS e terminar em `/billing/stripe/return`. Ative o perfil `stripe-sandbox` com `SPRING_PROFILES_ACTIVE` para guardar os vínculos em `data/`.

Aponte os eventos de checkout, assinatura e fatura para `POST /billing/stripe/webhook`. Comece o pagamento pelo app e use no Stripe o mesmo e-mail da conta Viajá. Ao consultar a assinatura, a API também percorre as páginas de checkouts completos do Payment Link para recuperar pagamentos confirmados cujo webhook ainda não atualizou a conta.

## Destinos e planejamento com dados reais

`GET /discovery/destinations/countries` lista países ISO localizados. `GET /discovery/destinations/cities?q=Paris&country=FR` consulta cidades no Google, com no mínimo dois caracteres. Omita `country` para busca mundial. O resultado contém `id` e `label`. Use o ID em `GET /discovery/places?destinationId=...` para explorar sem criar registros. Para criar uma viagem, importe o destino com `POST /discovery/destinations/cities` e corpo `{"id":"ID_GOOGLE"}`, autenticado; use o ID interno da cidade retornada.

A busca Google aceita categoria, nota mínima e faixa de preço, incluindo `PRICE_LEVEL_FREE`. A ordenação disponível é `relevance`; ordenar uma página isolada por nota ou nome não garantiria ordem global. `total=-1` indica total desconhecido; use `nextPageToken` para continuar e mostre a quantidade carregada. O viewport do destino Google delimita a busca, sem descartar lugares por diferenças textuais de abreviação de estado. Territórios são excluídos dos resultados visitáveis.

A importação de lugares vincula a cidade pela identidade geográfica, preserva sete casas decimais nas coordenadas e comporta referências de fotos longas. Registros antigos sem cidade são reparados ao reimportar. Desativar seed não exclui demonstrações já gravadas.

Para propostas da Vi, a API consulta e importa até 20 atrações Google do destino e usa lugares Google persistidos da cidade. Sem candidatos ou em caso de erro, informa indisponibilidade. A proposta só altera o roteiro após aprovação; repetir a aplicação não duplica paradas.

Validação local: 42 testes passaram. O fluxo integrado usa Spring/H2 reais e dublês dos provedores externos para verificar importação de destino, precisão, candidatos e aplicação idempotente. Essa evidência não comprova chamadas reais Google/Gemini nem persistência no Render.

## Exploração por mapa e galeria

`GET /discovery/area?south=48.82&west=2.25&north=48.9&east=2.4&type=museum` busca na área visível. Aceita também `q`, `minRating`, `priceLevel`, `page` e `pageToken`. Mantenha todos os filtros e limites ao continuar uma página. Coordenadas inválidas são rejeitadas; resultados sem posição ou fora da área não aparecem no mapa.

Detalhes Google incluem `photos`: cada item contém `name`, `authors` (`displayName`, `uri`) e `googleMapsUri` quando fornecido. Resolva a imagem por `/places/photos?name=...`; carregue conforme a navegação da galeria e exiba seus créditos. Consultar um ID interno de lugar Google busca os detalhes atuais no provedor e preserva `localId`.

Validação de 01/01/2027: `clean verify` passou 43 testes. Render respondeu após 168,6 segundos; busca, continuação e detalhes reais foram consultados. A versão nova, executada localmente sem seed com Google real, retornou 20 lugares de Paris mais 18 novos na continuação, 20 museus em busca por área e 10 fotos em detalhes. Duas fotos foram baixadas com HTTP 200. O app foi testado no emulador contra essa instância. Nenhum deploy foi realizado; os novos contratos precisam ser publicados com o app.
