# 2.0.0 • Prévia de desenvolvimento

- Início compacto em português com seleção de instância, conta, progresso e controles próprios.
- O gerenciamento avançado abre em outra janela. A pasta de dados da V1 continua em uso.
- Entrada oficial Microsoft obrigatória. Perfis offline antigos permanecem armazenados.
- Distribuição portátil x64 e instalação por usuário com Java incluído.
- Verificação de releases estáveis exige chave pública Ed25519 na compilação.
- A prévia local não inclui chave de produção nem assinatura Authenticode. Validação Windows pendente.

# Changelog

## 0.1.15

- unifica os modais do Sleep dentro da janela, com dimensões e ações consistentes;
- alinha os botões das seções de Contas sem deixar controles soltos nos cards;
- troca o diagnóstico genérico de login por detalhes sanitizados do Minecraft Services;
- atualiza a verificação de propriedade para o endpoint atual `/entitlements/license?requestId=...`;
- remove efeitos/foco que criavam bordas claras ao redor de painéis arredondados;
- mantém o fluxo Microsoft/Xbox/XSTS alinhado ao Prism Launcher atual, usando o Client ID próprio do Sleep.

## 0.1.14

- Microsoft/Minecraft authentication aligned with Prism/MultiMC current launcher flow: `/launcher/login`, `xtoken`, `PC_LAUNCHER`, Xbox contract header and current Xbox scopes.
- Closing the Sleep window now guarantees launcher JVM termination after JavaFX cleanup.
- Background launch prewarm is interrupted during shutdown.
- Persistent Gradle daemon disabled for development builds so it does not remain in Task Manager after `gradlew run`.


## 0.1.13
- Removido o subsistema de áudio JavaFX para reduzir memória e dependências em runtime.
- Removido o som atual de navegação/launch; um efeito de launch melhor poderá voltar via áudio nativo do Windows.
- Startup prewarm não faz mais varredura completa de instalações Java.
- Heap do launcher ajustado para 32–384 MB com Serial GC, separado da memória do Minecraft.
- Memória máxima do daemon Gradle de desenvolvimento reduzida de 2 GB para 1 GB.

# Sleep Launcher changelog

## 0.1.12 - 2026-08-29

- Corrige a compilação do modal de perfil offline em `SettingsPage`: o helper de formulário usado pelo campo de nome agora existe na própria página.
- Revisão de chamadas do mesmo helper para evitar nova falha de símbolo durante `compileJava`.

## 0.1.11 - 2026-08-29

- Diálogos JavaFX usam janela transparente e borda escura, removendo os cantos/bordas brancas ao redor de painéis arredondados.
- Perfil offline ganhou diálogo próprio, sem o ícone azul padrão do `TextInputDialog`.
- Sons de navegação foram removidos; apenas o feedback de início do Minecraft permanece.
- Criação de instâncias separa o catálogo oficial em **Lançamentos**, **Snapshots** e **Antigas**.
- Resource packs e shaders agora seguem a mesma ordem de ações dos mods: `Abrir pasta` e depois `Explorar Modrinth`.
- Compatibilidade legada: suporte ao placeholder `${game_assets}` e materialização de assets `virtual`/`map_to_resources`, incluindo conjuntos `legacy`/`pre-1.6`.
- Preparação de launch ficou mais rápida com cache de Java detectado, metadata resolvida da instância, manifest oficial e sessão Minecraft válida em memória.
- A instância selecionada é pré-aquecida em segundo plano para reduzir trabalho depois do clique em Jogar.

## 0.1.10 - 2026-08-29

- Biblioteca: instâncias agora são botões compactos de altura fixa.
- Modrinth passou a carregar projetos populares automaticamente ao abrir.
- Resource packs e shaders ganharam navegação/instalação pelo Modrinth.
- Mods resolvem dependências obrigatórias antes do download e pedem confirmação para instalar o conjunto.
- Dependências opcionais continuam fora da instalação automática.
- Navegador Modrinth agora usa overlay nativo da janela do Sleep, sem fundo quadrado do Dialog padrão.
- `SLEEP` centralizado no topo da sidebar.
- Informações internas de Client ID/configuração foram removidas da interface do usuário.
- Discord Rich Presence usa por padrão o Application ID `1543135584522870904`.
- Feedback sonoro discreto adicionado à navegação e ao início do jogo.
- Cards do changelog receberam mais conteúdo sem aumentar verticalmente a Home.

## 0.1.9 - 2026-08-29

- Discord Rich Presence minimalista via IPC local no Windows.
- Presence mostra apenas estado essencial, versão/loader e tempo da sessão.
- Reconnect silencioso se o Discord abrir depois do launcher.
- Perfil offline/local habilitado por padrão.

## 0.1.8 - 2026-08-29

- Home reorganizada: instância ativa permanece no topo e o changelog fica em seção própria logo abaixo.
- Métricas de conta, instalação e tempo jogado continuam dentro do painel principal da instância.
- Changelog usa cards de largura fixa lado a lado com rolagem horizontal, sem crescer verticalmente.


## 0.1.7 - 2026-08-29

- Biblioteca ganhou um rail fixo de instâncias; o item selecionado não muda mais de posição por causa de foco/scroll.
- Navegação interna de Configurações agora mantém largura fixa e não colapsa para reticências.
- Modal de erro foi reduzido e ganhou detalhes técnicos expansíveis em vez de ocupar quase toda a janela.
- Mensagem de `Invalid app registration` agora deixa claro que Microsoft/Xbox/XSTS concluíram e separa os detalhes técnicos.
- Home ganhou painel discreto de changelog no estilo visual do Sleep Launcher.
- Ajustes de espaçamento, hierarquia e contraste em Biblioteca, Configurações e diálogos.

## 0.1.6 - 2026-08-29

- Mensagens de erro agora aparecem como overlay dentro da janela do Sleep, em vez de uma janela flutuante separada.
- Mensagens longas de erro ganharam rolagem própria.
- Instancias e detalhes da Biblioteca agora usam scroll quando o conteudo excede a area visivel.
- Adicionado perfil offline de teste, habilitado somente com `SLEEP_ENABLE_OFFLINE_TEST=true`; destinado a UI/singleplayer/local e sem autenticacao online/Realms.
- Contas agora identificam visualmente Microsoft vs perfil offline de teste.
- Preparado fluxo para validar o Client ID do Azure sem exigir ou expor client secret.

## 0.1.5 - 2026-08-29

- Corrige compilação da Biblioteca: `InstanceService.directoryFor(...)` agora é tratado dentro da UI quando o diretório não pode ser resolvido.
- Mantém a tela funcional e mostra um estado de erro interno em vez de propagar `IOException`.

# Changelog


## 0.1.4 - 2026-08-29

- Corrige runtime de testes no Gradle adicionando explicitamente JUnit Jupiter Engine e JUnit Platform Launcher.
- Mantém SpotBugs como análise não-fatal enquanto os avisos são corrigidos gradualmente.
- Recomenda testar esta versão em uma pasta limpa para evitar resíduos de builds anteriores.

## 0.1.2 - 2026-08-29

- Corrige `WindowChrome.root()` para retornar um `Parent` válido ao criar a `Scene`.
- Corrige helper `message(Throwable)` ausente em `HomePage`.
- Atualiza scripts de packaging para 0.1.2.
- Mantém as melhorias visuais e de instalação introduzidas na 0.1.1.

## 0.1.1

- Barra de título própria escura; a barra branca nativa do Windows foi removida da janela principal.
- Controles próprios de minimizar, maximizar/restaurar e fechar.
- Resize manual para a janela undecorated.
- Diálogos e alertas agora usam visual escuro do Sleep, sem titlebar branca nativa.
- Tela de Instâncias refeita: linhas mais limpas, status legível e botão de ações compacto.
- Menu de ações da instância refeito.
- Criar/importar uma instância agora inicia a instalação automaticamente.
- Alterar Minecraft/loader em Editar instância inicia a reinstalação necessária ao salvar.
- Editar instância dividido em Geral e Avançado.
- Configurações refeitas com categorias internas e layout consistente.
- Home e Biblioteca receberam acabamento visual e mensagens de estado mais legíveis.
- Erro `Invalid app registration` continua tratado separadamente porque depende da autorização do Client ID no Minecraft Services.

## 0.1.4 - 2026-08-29

- corrige HTTP 416 ao retomar downloads parciais: valida `.part` completo ou reinicia sem `Range`
- redesenha diálogos de erro/confirmacao sem o icone grande do Alert nativo
- adiciona Client ID Microsoft configuravel por `SLEEP_MICROSOFT_CLIENT_ID`/`sleep.microsoft.clientId`
- deixa explicito na tela de Contas quando Minecraft Services bloqueia o registro do aplicativo
- refaz Biblioteca por instancia/versao
- adiciona navegador de mods via Modrinth filtrado por Minecraft + loader
- instala mod e dependencias obrigatorias diretamente na pasta `mods` da instancia com verificacao SHA-1
