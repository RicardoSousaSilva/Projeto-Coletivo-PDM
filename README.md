# Projeto Coletivo PDM – Partilha de viagens por lobbies

Aplicação Android desenvolvida no âmbito da unidade curricular **Programação de Dispositivos Móveis** (Faculdade de Engenharia, Departamento de Informática).

- **Grupo n.º:** 22
- **Elementos:** Ricardo Jorge Sousa Silva, nº 53721
                 Tiago Gonçalves Cabralm nº53719
- **Versão:** [tag/commit A PREENCHER] (versão de trabalho)
- **Relatório:** [link ou caminho para o relatório no repositório, A PREENCHER]

## O que faz

Os utilizadores pesquisam um destino num mapa, veem os lobbies (grupos de até 4 pessoas) com destino a menos de 1 km e entram num deles para dividir o preço da viagem. Quando o lobby enche, ou o tempo acaba com pelo menos 2 membros, fecha; segue-se uma curta janela de cancelamento, o pagamento (simulado) e a avaliação dos colegas.

Funcionalidades: registo e login (e-mail/palavra-passe e conta Google), mapa com localização e lobbies em tempo real, pesquisa de destino com sugestões, criação/entrada/saída de lobbies, pagamento simulado, avaliações, perfil com fotografia, histórico de viagens e tema claro/escuro.

**Simulado nesta versão:** o pagamento (só regista valor e hora) e o preço da viagem (2,50 € + 0,90 €/km, com a distância em linha reta × 1,3).

## Tecnologias e versões

| Item | Versão |
|---|---|
| Linguagem | Kotlin |
| Android Gradle Plugin | 9.3.3 |
| Gradle (wrapper) | 9.5.0 |
| JDK para compilar | 17 ou superior |
| `compileSdk` / `targetSdk` / `minSdk` | 37 / 37 / 29 (Android 10) |
| Firebase BoM | 34.17.0 (Authentication, Firestore, Analytics) |
| Plugin Google Services | 4.6.0 |
| Navigation Component | 2.8.9 |
| osmdroid | 6.1.20 |
| Play Services Location | 21.3.0 |
| AndroidX Credentials / googleid | 1.3.0 / 1.1.1 |
| Material Components | 1.14.0 |

Serviços externos: Firebase (Auth e Firestore), mosaicos do OpenStreetMap e API pública Photon (`photon.komoot.io`) para pesquisa de locais. É necessária ligação à internet.

## Estrutura

```
app/src/main/java/pt/ubi/pdm/projeto/
├── MainActivity.kt            # Activity única + NavHost e barra de abas
├── LoginFragment.kt, AuthViewModel.kt, AuthRepository.kt
├── PaymentFragment.kt, RatingFragment.kt, ProfileFragment.kt
├── UserRepository.kt, Utilizador.kt, Tema.kt
├── data/                      # Lobby, LobbyRepository, GeocodingRepository
└── ui/{map,lobby,perfil,nav}/ # mapa, lobby, perfil e navegação por abas
app/src/main/res/navigation/nav_graph.xml
firestore.rules                # regras de segurança do Firestore
app/google-services.json.example
```

## Configuração (importante)

Por segurança, o ficheiro **`app/google-services.json` não está neste repositório**. Contém os identificadores do projeto Firebase usado pelo grupo e é entregue em separado, por canal reservado. Há três formas de executar a aplicação:

### Opção A: instalar o APK (mais simples)

O APK pré-compilado foi entregue por canal reservado (ou está nas *Releases* deste repositório, se o acesso o permitir). Basta instalá-lo num dispositivo ou emulador com Android 10 ou superior:

```bash
adb install app-debug.apk
```

O login com e-mail funciona em qualquer dispositivo. O **login com Google** funciona com o APK entregue, porque foi assinado com a chave registada no Firebase.

### Opção B: compilar com o `google-services.json` fornecido

1. Clonar o repositório e abrir a pasta no Android Studio (versão recente, com JDK 17 ou superior).
2. Copiar o `google-services.json` recebido para `app/google-services.json`.
3. Executar **Run ▶** ou, na linha de comandos:
   ```bash
   ./gradlew assembleDebug      # Windows: gradlew.bat assembleDebug
   ```
   O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

Sem o ficheiro, a compilação falha com a mensagem *"File google-services.json is missing"*.

> O login com Google só funciona em compilações assinadas com uma chave cuja impressão digital SHA-1 esteja registada no Firebase. Numa compilação feita noutra máquina (chave de *debug* diferente), o botão Google falha, mas o registo e login por e-mail funcionam. Para ativar o Google, enviar ao grupo o SHA-1 obtido com `./gradlew signingReport`.

### Opção C: usar um projeto Firebase próprio

1. Em [console.firebase.google.com](https://console.firebase.google.com), criar um projeto.
2. **Authentication → Sign-in method:** ativar *E-mail/palavra-passe* e *Google* (definir o e-mail de suporte).
3. **Firestore Database:** criar a base de dados em modo de produção.
4. **Regras:** colar o conteúdo de `firestore.rules` no separador *Regras* e publicar.
5. **Definições do projeto → As tuas apps:** registar uma app Android com o pacote `pt.ubi.pdm.projeto` e a impressão digital SHA-1 (`./gradlew signingReport`, variante *debug*).
6. Descarregar o `google-services.json` para `app/` (há um modelo em `app/google-services.json.example`) e compilar como na opção B.

Não são necessários índices compostos nem dados iniciais: as coleções (`users`, `lobbies` e subcoleções) são criadas pela própria app.

## Regras de segurança do Firestore

Estão em `firestore.rules`. Resumo do que impõem:

- só utilizadores autenticados leem dados;
- cada utilizador cria o seu perfil (nota inicial 0) e não pode alterar a própria nota; outros só podem somar uma avaliação e manter a média entre 0 e 5;
- um lobby só é criado em nome do próprio, e quem não é criador só pode alterar `membros`, `estado` e `cancelaAte`;
- avaliações: só membros do lobby, nota inteira de 1 a 5, uma vez por pessoa (o id é `avaliador_avaliado`), sem alterações posteriores;
- pagamentos: cada utilizador só lê e cria o seu, e apenas se for membro do lobby;
- tudo o resto está bloqueado.

Limitações conhecidas: como a lógica de entrar/sair corre no cliente, qualquer utilizador autenticado pode alterar `membros`/`estado` de um lobby; a regra de avaliação não prova que a avaliação existe, e o pagamento não valida estado do lobby nem valor. Numa versão futura estas validações devem passar para o servidor (Cloud Functions).

## Como testar

**Contas e dispositivos.** Para o fluxo completo são precisas **duas contas** (dois emuladores ou um emulador e um telemóvel). Registar as contas na própria app. As contas de teste usadas pelo grupo são fornecidas por canal reservado e nunca ficam no repositório. Para o Google, o emulador deve ter uma imagem com Google Play.

**Localização.** No emulador, definir a posição em *Extended controls → Location* (por exemplo, a Covilhã: 40.2806, -7.5031). Sem permissão de localização, a app centra na Covilhã.

**Cenário principal**
1. Conta A: tocar no mapa ou pesquisar um destino, abrir a lista e **criar um lobby** (tempo de fecho e janela de cancelamento à escolha).
2. Conta B: pesquisar um destino a menos de 1 km e **entrar** no lobby.
3. Esperar pelo fim do tempo (ou ocupar os 4 lugares): o lobby fecha e começa a contagem de cancelamento.
4. Durante a janela, **cancelar** devolve o lobby ao estado aberto; depois dela segue-se o **pagamento** e a **avaliação**.
5. No **Perfil**, confirmar a nota média, o histórico de viagens, a mudança de fotografia e o tema.

**Teste a solo.** Em `LobbyRepository.kt`, alterar `MIN_MEMBROS` de 2 para 1 para um lobby com apenas o criador fechar ao fim do tempo (escolher 1 minuto). Voltar a 2 no final.

**Testes automáticos** (nesta versão só existem os de exemplo):
```bash
./gradlew test                    # testes unitários
./gradlew connectedAndroidTest    # testes instrumentados (requer dispositivo/emulador)
```

## Permissões

`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` (pedidas em tempo de execução; a app funciona sem elas). A fotografia de perfil usa o seletor do sistema, sem permissões de armazenamento.

## Segurança e ficheiros que não devem ser versionados

O repositório não contém palavras-passe, chaves privadas nem contas de teste. Estão no `.gitignore`: `app/google-services.json`, `local.properties`, `.idea/`, `.gradle/`, `.kotlin/` e as pastas `build/`.

## Limitações conhecidas

- O fecho por tempo é pedido por um cliente com o lobby aberto no ecrã; não há processo no servidor.
- O pagamento e o preço são simulados.
- Não há notificações push, nem lotação configurável (fixa em 4).
- A pesquisa depende de um serviço público gratuito (Photon), sujeito a limites de utilização.

## Referências

Documentação do Android, do Firebase (Firestore, Authentication), do osmdroid e da API Photon; ver o relatório para a lista completa.
