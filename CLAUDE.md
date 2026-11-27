# CLAUDE.md — Synapse (NeoForge 1.21.1)

- **Nome:** Synapse
- **Mod id:** `synapse`
- **Classe principal:** `Synapse`

## Visão geral
Mod técnico de Minecraft **para uso pessoal**, inspirado em Ender IO, Mekanism e Applied Energistics 2.
Fase atual: **lado "Ender IO"**, com geradores, cabos de energia, máquinas de processamento e upgrades.
A logística estilo AE2 (rede de itens, storage, crafting automático) vem depois e **não deve ser iniciada agora**.

Prioridades, nesta ordem: **funcionar → código limpo e extensível → performance → visual**.
Não há balanceamento para servidor público. Valores de energia e tempo podem ser ajustados livremente.

## Stack fixa (não mudar sem eu pedir)
- Minecraft **1.21.1**
- **NeoForge 21.1.x** (projeto baseado no MDK oficial com ModDevGradle)
- **Java 21**
- Gradle (wrapper do MDK), sem plugins extras sem necessidade
- Pacote base: `dev.pedrocmpg.synapse`

## Regras de API (IMPORTANTE)
Use **somente APIs do NeoForge 1.21.1**. Nada de Forge antigo (1.20.1 ou anterior), Fabric ou MCP mappings.
Se não tiver certeza de uma assinatura, **consulte o código de referência (seção Referências) ou os sources do Minecraft/NeoForge no Gradle** antes de escrever. Não chute.

Pontos que mudaram na 1.21 e costumam sair errados:
- **Registro:** `DeferredRegister.createBlocks/createItems`, `DeferredBlock`/`DeferredItem`, `DeferredRegister.create(Registries.X, MODID)`. Registrar no construtor do mod via `IEventBus`.
- **ResourceLocation:** `ResourceLocation.fromNamespaceAndPath(...)`. O construtor `new ResourceLocation(...)` não existe mais.
- **ItemStack:** usa **Data Components** (`DataComponents`, `DataComponentType` próprios registrados). **Não** usar NBT direto no ItemStack (`getTag()`/`getOrCreateTag()` não existem).
- **BlockEntity save/load:** `saveAdditional(CompoundTag, HolderLookup.Provider)` e `loadAdditional(CompoundTag, HolderLookup.Provider)`.
- **Capabilities:** sistema novo do NeoForge. `Capabilities.EnergyStorage.BLOCK`, `Capabilities.ItemHandler.BLOCK`, registradas no `RegisterCapabilitiesEvent`. Não existe `LazyOptional` nem `getCapability` antigo.
- **Energia:** FE via `IEnergyStorage` (pode estender `EnergyStorage` do NeoForge). Isso garante compatibilidade com Mekanism, AE2 etc.
- **Inventário:** `ItemStackHandler` do NeoForge.
- **Menus/GUI:** `IMenuTypeExtension.create(...)` para menus com dados extras, `RegisterMenuScreensEvent` para ligar tela ↔ menu.
- **Sincronização de GUI:** `ContainerData` sincroniza como **short (16 bits)**. Energia acima de 32767 precisa ser dividida em duas partes ou ir por payload próprio.
- **Rede:** `CustomPacketPayload` + `StreamCodec`, registrados no `RegisterPayloadHandlersEvent`.
- **Receitas:** `Recipe<T extends RecipeInput>`, `RecipeSerializer` com `MapCodec` + `StreamCodec`, `RecipeType` próprio.
- **Datagen:** `GatherDataEvent` para blockstates, modelos, loot tables, receitas, tags e lang.

## Arquitetura
```
dev.pedrocmpg.synapse
├── Synapse.java          # entrypoint, liga os registros ao event bus
├── registry/                # ModBlocks, ModItems, ModBlockEntities, ModMenus, ModRecipes, ModDataComponents
├── energy/                  # implementação de IEnergyStorage, helpers de transferência
├── machine/
│   ├── base/                # MachineBlock, MachineBlockEntity, MachineMenu, MachineScreen (genéricos)
│   ├── generator/           # geradores
│   └── processing/          # máquinas de processamento
├── conduit/                 # cabos (bloco, block entity, lógica de conexão)
├── recipe/                  # tipos, serializers e inputs de receita
├── network/                 # payloads
├── client/                  # telas, renderers, registro client-side
└── datagen/                 # providers
```

Princípios:
- **Toda máquina herda de `MachineBlockEntity`**, que já cuida de buffer de energia, inventário, progresso, save/load, sync com o menu e capabilities. Uma máquina nova deve ser majoritariamente configuração + lógica de receita.
- **Lado do servidor manda.** Lógica de tick só no servidor; o cliente só renderiza.
- **Receitas por datapack** (JSON gerado no datagen), nunca hardcoded em Java.
- **Cabos v1:** cada cabo conecta aos vizinhos e repassa energia (push simples), **sem rede global**. Rede em grafo só se a performance pedir, e apenas quando eu solicitar.
- Constantes de balanceamento (capacidade, FE/tick, tempo de processo) centralizadas, idealmente em config (`ModConfigSpec`).

## Convenções
- Código e nomes em **inglês**; comentários e commits podem ser em português.
- IDs de registro em `snake_case` (`basic_generator`, `energy_conduit`).
- Toda string visível ao jogador vai pro lang (`en_us.json` e `pt_br.json`) via datagen.
- Assets (texturas) em `src/main/resources/assets/synapse/textures/`. Se faltar textura, use placeholder simples e anote no TODO, sem bloquear a tarefa.
- Commits pequenos e por feature, mensagem no formato `feat: ...`, `fix: ...`, `refactor: ...`.

## Fluxo de trabalho
- **Compilar:** `./gradlew build`
- **Rodar o jogo:** `./gradlew runClient`
- **Gerar dados:** `./gradlew runData`. Rodar sempre que mexer em receitas, modelos, loot, tags ou lang.
- **Crash ou bug:** ler `run/logs/latest.log` (e `run/crash-reports/` se houver; o ModDevGradle usa `run/`, não `runs/client/`) **antes** de propor correção. Citar a linha do stack trace relevante.
- Antes de cada etapa do roadmap: apresentar um **plano curto** (arquivos a criar/alterar) e esperar meu ok.
- Ao terminar uma etapa: garantir que `build` passa, listar o que testar no jogo e **parar**. Não emendar a próxima etapa sozinho.
- Mudanças relevantes devem ser registradas no meu vault Obsidian (pasta do projeto: Visão Geral, Arquitetura, Decisões, Log de Mudanças).

## Referências (somente leitura)
Clonados em `./referencias/` (dentro do projeto, ignorados pelo git; não fazem parte do código, nunca editar). Todos em Minecraft 1.21.1:
- `referencias/Mekanism` (branch `1.21.x`, Mekanism 10.7.x): energia, máquinas, upgrades
- `referencias/EnderIO` (branch `1.21.1`): conduits, máquinas, GUI
- `referencias/Applied-Energistics-2` (branch `1.21.1`): para a fase de logística
- MDK / exemplos do NeoForge: não clonado; o MDK-1.21.1-ModDevGradle foi usado como base do projeto

Ao reclonar, conferir `minecraft_version=1.21.1` no `gradle.properties` (no EnderIO está em `gradle/libs.versions.toml`).

## JDK
Java 21 obrigatório. Se o `java` do PATH não for o 21, definir `JAVA_HOME` (ex.: Temurin 21 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`) antes de rodar o Gradle.

Use-os para **confirmar como a API é usada na prática**. Não copie classes inteiras: entenda o padrão e escreva uma versão enxuta.

## Roadmap
- [ ] **Etapa 0:** setup do MDK, mod id, `build` e `runClient` funcionando
- [ ] **Etapa 1:** base de máquina (`MachineBlockEntity`, menu e tela genéricos) + **Gerador simples** (queima combustível → FE, GUI com barra de energia e de queima)
- [ ] **Etapa 2:** **Cabo de energia** (conexão visual com vizinhos, transferência push, capability exposta)
- [ ] **Etapa 3:** **Máquina de processamento** (ex.: Alloy Smelter) com `RecipeType` próprio, receitas via datagen e GUI com progresso
- [ ] **Etapa 4:** **Upgrades e tiers** (slots de upgrade, velocidade/eficiência, tiers de máquina e cabo)
- [ ] **Etapa 5:** configuração de lados (input/output por face), redstone control
- [ ] _Futuro (não iniciar):_ rede de itens / storage / terminal estilo AE2

## Não fazer
- Não trocar versão do Minecraft, NeoForge, Java ou mappings.
- Não adicionar dependências de outros mods (Mekanism, AE2, JEI etc.) sem eu pedir. Compatibilidade vem via capabilities padrão.
- Não implementar rede em grafo, multiblocos ou renderização complexa antes da hora.
- Não deixar código morto, TODOs sem explicação ou classes "Utils" genéricas.
