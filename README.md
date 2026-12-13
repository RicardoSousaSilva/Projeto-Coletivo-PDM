# RideShare – Partilha de viagens por lobbies

Aplicação Android desenvolvida no âmbito da unidade curricular **Programação de Dispositivos Móveis** (Faculdade de Engenharia, Departamento de Informática). O nome da app no telemóvel e no ecrã de entrada é **RideShare**; no relatório o projeto chama-se «Lobbies de Viagem».

- **Grupo n.º:** 22
- **Elementos:** Ricardo Jorge Sousa Silva (n.º 53721) e Tiago Gonçalves Cabral (n.º 53719)
- **Versão entregue:** `v1.0` (tag do Git; no `app/build.gradle.kts` é `versionName = "1.0"`)
- **Relatório:** [`docs/Relatorio_Mini-Projeto_PDM.pdf`](docs/Relatorio_Mini-Projeto_PDM.pdf)

## O que faz

Os utilizadores verificam o Cartão de Cidadão, pesquisam um destino num mapa, veem os lobbies (grupos de até 4 pessoas) com destino a menos de 1 km, ordenados pela recolha mais próxima de si, e entram num deles para dividir o preço da viagem. O preço de cada um é o total a dividir por quem está no lobby no momento (sozinho paga o total, com duas pessoas metade, e assim por diante). Quando o lobby enche, ou o tempo acaba com pelo menos 2 membros, fecha; segue-se uma curta janela de cancelamento, o pagamento (simulado) e a avaliação dos colegas.

Funcionalidades:
- registo e login (e-mail/palavra-passe e conta Google);
- **verificação do Cartão de Cidadão** (foto da frente e do verso) obrigatória antes de usar a app;
- mapa com localização e lobbies em tempo real, pesquisa de destino com sugestões e lista ordenada pela recolha mais próxima (com a distância);
- criação, entrada e saída de lobbies, com temporizadores iguais em todos os telemóveis (relógio acertado com o servidor);
- preço por pessoa atualizado quando alguém entra ou sai;
- pagamento simulado com **MB WAY, cartão ou PayPal**;
- avaliações entre utilizadores;
- perfil com fotografia, **alterar nome**, histórico de viagens (com detalhe de cada viagem) e tema claro/escuro;
- navegação por abas e por gesto (deslizar para mudar de aba e, no detalhe de uma viagem, para voltar).

**Simulado nesta versão:**
- o pagamento: só regista o valor, o método (com uma referência mascarada, por exemplo «Cartão •••• 4242») e a hora; o número do cartão e o CVV nunca são guardados;
- o preço da viagem (2,50 € + 0,90 €/km, com a distância em linha reta × 1,3);
- a verificação do Cartão de Cidadão: confirma que as duas fotos foram tiradas e enviadas, mas **não valida o conteúdo** das imagens.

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
├── data/                      # Lobby, LobbyRepository, GeocodingRepository,
│                              # RelogioServidor, MetodoPagamento
└── ui/{map,lobby,perfil,verificacao,nav}/
                               # mapa, lobby, perfil, verificação do CC e navegação por abas
app/src/main/res/navigation/nav_graph.xml
firestore.rules                # regras de segurança do Firestore
app/google-services.json       # configuração do projeto Firebase do grupo
```

## Instalação e execução

O ficheiro **`app/google-services.json` está neste repositório**, para a aplicação compilar e ligar ao Firebase do grupo sem passos extra. Contém apenas os identificadores do projeto Firebase (ids do projeto e da app e a chave de API de cliente), que a documentação do Firebase indica que não são segredos: o acesso aos dados é controlado pela autenticação e pelas regras do Firestore (`firestore.rules`), não por este ficheiro. Não contém palavras-passe nem chaves privadas, e as contas de teste não estão no repositório. Há duas formas de ter a aplicação a funcionar (A e B) e uma terceira, para quem prefira usar o seu próprio Firebase (C).

### Opção A: instalar o APK (a mais simples)

O APK (`app-debug.apk`) foi entregue por canal reservado e **não está publicado neste repositório nem nas *Releases***. Não é preciso Android Studio: a configuração do Firebase já vai dentro do APK.

**Num telemóvel Android (10 ou superior)**
1. Copiar o `app-debug.apk` para o telemóvel (cabo USB, email, Drive ou o próprio navegador).
2. Abrir o ficheiro no telemóvel (por exemplo, na app *Ficheiros*).
3. Se o Android pedir, permitir a instalação de apps desta origem (*Definições → Instalar apps desconhecidas*, para a app que abriu o ficheiro).
4. Carregar em **Instalar**. Se o Google Play Protect avisar que a app não foi verificada, escolher *Instalar mesmo assim*.
5. Abrir a app **RideShare** e permitir a localização quando for pedida (a app também funciona sem ela, mas não deixa criar lobbies).

**Num emulador do Android Studio**
- Arrastar o `app-debug.apk` para a janela do emulador, ou, com o emulador a correr:
  ```bash
  adb install app-debug.apk
  ```
- Para o login com Google, o emulador tem de ter uma imagem **com Google Play** e uma conta Google iniciada. O login com e-mail funciona sempre.
- Para a verificação do Cartão de Cidadão, o emulador precisa de uma câmara (a câmara virtual do Android Studio serve; ver «Como testar»).

### Opção B: compilar a partir do ZIP do GitHub

1. No GitHub, abrir o repositório, carregar em **Code → Download ZIP** e extrair o ficheiro (resulta numa pasta como `Projeto-Coletivo-PDM-master`).
2. Instalar o **Android Studio** (versão recente). Ele traz o JDK necessário (17 ou superior).
3. O `google-services.json` já vem no repositório, em `app/google-services.json` (ao lado do `build.gradle.kts` da app), por isso não é preciso copiar nada.
4. No Android Studio: **File → Open** e escolher a pasta extraída. Esperar que o *Gradle Sync* termine (precisa de internet para descarregar o Gradle 9.5.0 e as dependências). Se o Android Studio pedir para instalar o **Android SDK 37**, aceitar.
5. Escolher um telemóvel ligado por USB (com a depuração USB ativa) ou um emulador (API 29 ou superior) e carregar em **Run ▶**.

Na linha de comandos, em alternativa (na pasta extraída):
```bash
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```
O APK fica em `app/build/outputs/apk/debug/app-debug.apk` e instala-se como na opção A.

Se o `google-services.json` faltar (por exemplo, se for apagado), a compilação falha com *"File google-services.json is missing"*: basta repor o ficheiro do repositório em `app/` e voltar a compilar.

> **Login com Google:** só funciona em compilações assinadas com uma chave cuja impressão digital SHA-1 esteja registada no Firebase. No APK entregue funciona. Numa compilação feita noutra máquina (chave de *debug* diferente) o botão Google falha, mas o registo e o login por e-mail funcionam. Para ativar o Google nessa máquina, enviar ao grupo o SHA-1 obtido com `./gradlew signingReport`.

### Opção C: usar um projeto Firebase próprio

1. Em [console.firebase.google.com](https://console.firebase.google.com), criar um projeto.
2. **Authentication → Sign-in method:** ativar *E-mail/palavra-passe* e *Google* (definir o e-mail de suporte).
3. **Firestore Database:** criar a base de dados em modo de produção.
4. **Regras:** colar o conteúdo de `firestore.rules` no separador *Regras* e publicar. Este passo é obrigatório: as regras é que impõem a verificação do Cartão de Cidadão, e sem elas (ou com regras antigas) a verificação e os lobbies falham.
5. **Definições do projeto → As tuas apps:** registar uma app Android com o pacote `pt.ubi.pdm.projeto` e a impressão digital SHA-1 (`./gradlew signingReport`, variante *debug*).
6. Descarregar o `google-services.json` do novo projeto para `app/` (substitui o que vem no repositório) e compilar como na opção B.

Não são necessários índices compostos nem dados iniciais: as coleções (`users`, `lobbies` e subcoleções) são criadas pela própria app.

## Regras de segurança do Firestore

Estão em `firestore.rules`. Resumo do que impõem:

- só utilizadores autenticados leem dados;
- cada utilizador cria o seu perfil (nota inicial 0, cartão por verificar) e não pode alterar a própria nota; o nome tem de ter entre 1 e 40 caracteres; outros utilizadores só podem somar uma avaliação e manter a média entre 0 e 5;
- **verificação do Cartão de Cidadão:** as fotos ficam em `users/{uid}/documentos` (`cc_frente` e `cc_verso`), que só o próprio lê e cria, sem alterações posteriores; o campo `ccVerificado` só passa a verdadeiro se as duas fotos forem gravadas no mesmo pedido (`existsAfter`);
- criar, alterar e apagar lobbies, pagar e avaliar exigem `ccVerificado = true`; ler lobbies só exige sessão iniciada;
- um lobby só é criado em nome do próprio, e quem não é criador só pode alterar `membros`, `estado` e `cancelaAte`;
- avaliações: só membros do lobby, nota inteira de 1 a 5, uma vez por pessoa (o id é `avaliador_avaliado`), sem alterações posteriores;
- pagamentos: cada utilizador só lê e cria o seu, apenas se for membro do lobby e com um método válido (`mbway`, `cartao` ou `paypal`);
- tudo o resto está bloqueado.

Limitações conhecidas: como a lógica de entrar/sair corre no cliente, qualquer utilizador autenticado pode alterar `membros`/`estado` de um lobby; a regra de avaliação não prova que a avaliação existe, e o pagamento não valida estado do lobby nem valor. As fotos do Cartão de Cidadão são guardadas como texto (Base64) no Firestore e o seu conteúdo não é validado. Numa versão futura estas validações devem passar para o servidor (Cloud Functions).

## Como testar

**Contas e dispositivos.** Para o fluxo completo são precisas **duas contas** (dois emuladores ou um emulador e um telemóvel). Registar as contas na própria app. As contas de teste usadas pelo grupo são fornecidas por canal reservado e nunca ficam no repositório. Para o Google, o emulador deve ter uma imagem com Google Play.

**Verificação do Cartão de Cidadão (primeiro passo de cada conta).** Depois do login, a app pede uma foto da frente e outra do verso do cartão, com a câmara do sistema (não precisa de permissão de câmara). Só com as duas fotos o botão **Verificar** fica ativo; qualquer imagem serve, porque o conteúdo não é validado. Contas já existentes também passam por este ecrã na primeira vez. No emulador, a câmara virtual mostra uma cena de teste: basta tirar duas fotos. Para repetir o teste numa conta, pôr `ccVerificado` a `false` no documento `users/{uid}` na consola do Firebase.

**Localização.** No emulador, definir a posição em *Extended controls → Location* (por exemplo, a Covilhã: 40.2806, -7.5031). Sem permissão de localização, a app centra na Covilhã e a lista de lobbies ordena-se pela proximidade ao destino; para criar um lobby é obrigatório ter a localização ligada e permitida.

**Cenário principal**
1. Conta A: verificar o Cartão de Cidadão, tocar no mapa ou pesquisar um destino, abrir a lista e **criar um lobby** (tempo de fecho e janela de cancelamento à escolha).
2. Conta B: verificar o Cartão de Cidadão, pesquisar um destino a menos de 1 km e **entrar** no lobby. O preço por pessoa passa de X para X/2 nos dois ecrãs.
3. Esperar pelo fim do tempo (ou ocupar os 4 lugares): o lobby fecha e começa a contagem de cancelamento.
4. Durante a janela, **cancelar** devolve o lobby ao estado aberto; depois dela segue-se o **pagamento** (MB WAY, cartão ou PayPal) e a **avaliação**.
5. No **Perfil**, confirmar a nota média, o histórico de viagens (tocar numa viagem abre o detalhe; deslizar para a direita volta), a mudança de nome e de fotografia e o tema.

**Teste a solo.** Em `LobbyRepository.kt`, alterar `MIN_MEMBROS` de 2 para 1 para um lobby com apenas o criador fechar ao fim do tempo (escolher 1 minuto). Voltar a 2 no final.

**Testes automáticos.** O projeto só inclui os testes de exemplo gerados pelo Android Studio (`ExampleUnitTest` e `ExampleInstrumentedTest`); os testes feitos pelo grupo foram manuais (ver a secção 6 do relatório).
```bash
./gradlew test                    # testes unitários (apenas o exemplo)
./gradlew connectedAndroidTest    # testes instrumentados (requer dispositivo/emulador)
```

## Permissões

`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` (pedidas em tempo de execução; a app abre sem elas, mas não deixa criar lobbies). A fotografia de perfil usa o seletor do sistema e as fotos do Cartão de Cidadão usam a app de câmara do sistema (através de um `FileProvider`), por isso a app não precisa das permissões de armazenamento nem de câmara.

## Segurança e ficheiros que não devem ser versionados

O repositório não contém palavras-passe, chaves privadas nem contas de teste. Estão no `.gitignore`: `local.properties`, `.idea/`, `.gradle/`, `.kotlin/` e as pastas `build/`. O `app/google-services.json` está versionado de propósito, pelas razões indicadas na secção «Instalação e execução»: só tem identificadores do projeto, e quem protege os dados são as regras do Firestore.

## Limitações conhecidas

- O fecho por tempo é pedido por um cliente com o lobby aberto no ecrã; não há processo no servidor.
- O pagamento e o preço são simulados.
- A verificação do Cartão de Cidadão não valida o conteúdo das fotos.
- Não há notificações push, nem lotação configurável (fixa em 4).
- A pesquisa depende de um serviço público gratuito (Photon), sujeito a limites de utilização.

## Referências

Documentação do Android, do Firebase (Firestore, Authentication), do osmdroid e da API Photon; ver o relatório para a lista completa.
