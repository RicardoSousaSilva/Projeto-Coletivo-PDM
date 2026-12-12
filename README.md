# Projeto Coletivo PDM – Partilha de viagens por lobbies

Aplicação Android desenvolvida no âmbito da unidade curricular **Programação de Dispositivos Móveis** (Faculdade de Engenharia, Departamento de Informática).

- **Grupo n.º:** 22
- **Elementos:** Ricardo Jorge Sousa Silva (n.º 53721) e Tiago Gonçalves Cabral (n.º 53719)
- **Versão entregue:** `v1.0` (tag do Git; no `app/build.gradle.kts` é `versionName = "1.0"`)
- **Relatório:** [`docs/Relatorio_Mini-Projeto_Partilha_Viagens_TVDE.pdf`](docs/Relatorio_Mini-Projeto_Partilha_Viagens_TVDE.pdf)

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

## Instalação e execução

Por segurança, o ficheiro **`app/google-services.json` não está neste repositório**. Contém os identificadores do projeto Firebase usado pelo grupo e foi entregue em separado, por canal reservado. Há duas formas de ter a aplicação a funcionar (A e B) e uma terceira, para quem prefira usar o seu próprio Firebase (C).

### Opção A: instalar o APK (a mais simples)

O APK (`app-debug.apk`) foi entregue por canal reservado e, se o acesso o permitir, está também nas *Releases* deste repositório. Não é preciso Android Studio nem o `google-services.json`: a configuração já vai dentro do APK.

**Num telemóvel Android (10 ou superior)**
1. Copiar o `app-debug.apk` para o telemóvel (cabo USB, email, Drive ou o próprio navegador).
2. Abrir o ficheiro no telemóvel (por exemplo, na app *Ficheiros*).
3. Se o Android pedir, permitir a instalação de apps desta origem (*Definições → Instalar apps desconhecidas*, para a app que abriu o ficheiro).
4. Carregar em **Instalar**. Se o Google Play Protect avisar que a app não foi verificada, escolher *Instalar mesmo assim*.
5. Abrir a app **Projeto** e permitir a localização quando for pedida (a app também funciona sem ela).

**Num emulador do Android Studio**
- Arrastar o `app-debug.apk` para a janela do emulador, ou, com o emulador a correr:
  ```bash
  adb install app-debug.apk
  ```
- Para o login com Google, o emulador tem de ter uma imagem **com Google Play** e uma conta Google iniciada. O login com e-mail funciona sempre.

### Opção B: compilar a partir do ZIP do GitHub

1. No GitHub, abrir o repositório, carregar em **Code → Download ZIP** e extrair o ficheiro (resulta numa pasta como `Projeto-Coletivo-PDM-master`).
2. Instalar o **Android Studio** (versão recente). Ele traz o JDK necessário (17 ou superior).
3. Copiar o `google-services.json` recebido para a pasta **`app/`** (fica em `app/google-services.json`, ao lado do `build.gradle.kts` da app).
4. No Android Studio: **File → Open** e escolher a pasta extraída. Esperar que o *Gradle Sync* termine (precisa de internet para descarregar o Gradle 9.5.0 e as dependências). Se o Android Studio pedir para instalar o **Android SDK 37**, aceitar.
5. Escolher um telemóvel ligado por USB (com a depuração USB ativa) ou um emulador (API 29 ou superior) e carregar em **Run ▶**.

Na linha de comandos, em alternativa (na pasta extraída):
```bash
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```
O APK fica em `app/build/outputs/apk/debug/app-debug.apk` e instala-se como na opção A.

Se faltar o `google-services.json`, a compilação falha com *"File google-services.json is missing"*: basta copiá-lo para `app/` e voltar a compilar.

> **Login com Google:** só funciona em compilações assinadas com uma chave cuja impressão digital SHA-1 esteja registada no Firebase. No APK entregue funciona. Numa compilação feita noutra máquina (chave de *debug* diferente) o botão Google falha, mas o registo e o login por e-mail funcionam. Para ativar o Google nessa máquina, enviar ao grupo o SHA-1 obtido com `./gradlew signingReport`.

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

**Testes automáticos**:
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
