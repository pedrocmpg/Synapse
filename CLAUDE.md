# CLAUDE.md — Synapse (NeoForge 1.21.1)

- **Nome:** Synapse
- **Mod id:** `synapse`
- **Classe principal:** `Synapse`

## Visão geral
Mod técnico de Minecraft **para uso pessoal**, inspirado em Ender IO, Mekanism e Applied Energistics 2.
Synapse é um mod **grande e desafiador**, com progressão longa que exige exploração e planejamento. "Simples" vale só para a **ordem de construção** (base sólida antes), não para o resultado.
Fase atual: **lado "Ender IO"**, com geradores, conduits, tiers, minérios, Resonance Chamber, máquinas de processamento e upgrades.
A logística estilo AE2 (rede de itens, storage, crafting automático) vem depois e **não deve ser iniciada agora**.

- **Tema:** neural/bio-tech em nomes, materiais e mecânicas.
- **Nomes:** máquinas e itens têm nomes originais; evitar copiar nomes de outros mods.
- **Idioma:** conteúdo só em inglês por enquanto.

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
├── config/                  # ModConfigSpec
├── energy/                  # implementação de IEnergyStorage, helpers de transferência
├── tier/                    # enum/registro único de tiers
├── machine/
│   ├── base/                # MachineBlock, MachineBlockEntity, MachineMenu, MachineScreen (genéricos)
│   ├── generator/           # geradores
│   └── processing/          # máquinas de processamento (um bloco, menu e tela para todas; `ProcessingMachine` é a lista)
├── augment/                 # augments: tipos (`Augment`), contas (`AugmentEffects`), inventário e estresse
├── material/                # ligas (`SynapseAlloy`) e dusts (`SynapseDust`)
├── conduit/                 # bundle, tipos, rede em grafo, conexões por face (energy/, item/ por tipo)
├── resonance/               # Resonance Chamber (multibloco)
├── worldgen/                # minérios
├── item/                    # itens com comportamento próprio (ex.: chave inglesa)
├── recipe/                  # tipos, serializers e inputs de receita
├── network/                 # payloads
├── client/                  # telas, renderers, registro client-side
└── datagen/                 # providers
```
Os GameTests ficam fora disso, em `src/gametest/` (pacote `dev.pedrocmpg.synapse.gametest`), e não entram no jar.

Princípios:
- **Toda máquina herda de `MachineBlockEntity`**, que já cuida de buffer de energia, inventário, progresso, save/load, sync com o menu e capabilities. Uma máquina nova deve ser majoritariamente configuração + lógica de receita.
- **Lado do servidor manda.** Lógica de tick só no servidor; o cliente só renderiza.
- **Receitas por datapack** (JSON gerado no datagen), nunca hardcoded em Java.
- **Conduits formam redes em grafo**, uma por tipo (ver Design: Conduits).
- **Tiers vêm de um único enum/registro** (ver Design: Tiers).
- **Automação:** a capability de itens de uma máquina expõe uma visão restrita (`AutomationItemHandler`); a GUI usa o inventário direto.
- Constantes de balanceamento (capacidade, FE/tick, tempo de processo) centralizadas, idealmente em config (`ModConfigSpec`).

## Performance
- Nenhuma lógica por axon individual; tudo passa pela rede.
- Máquinas sem trabalho (sem input, sem espaço na saída ou sem energia) não processam nada no tick.
- Preferir modelos baked a `BlockEntityRenderer`; renderização dinâmica só quando for inevitável.
- Integrações com outros mods (JEI, Jade etc.) são sempre opcionais, nunca dependência obrigatória.

## Design do jogo (decisões)
O que está aqui é decisão tomada, mas **só é implementado na etapa correspondente do roadmap**.

### Tiers (valem para TUDO: máquinas, geradores, conduits, pilares)
- **Sparking → Pulsing → Surging → Cascading → Tempest**, mais **Epiphanic** (criativo).
- Epiphanic existe desde o início do sistema de tiers, mas **sem receita** (só criativo).
- Tempest fica **reservado no enum, sem implementação**, até a Etapa 23: o minério dele só vai ser obtido pela **Abyssal Phagocyte** (ver Conteúdo futuro).
- Tiers centralizados num enum/registro único (cor, multiplicadores de capacidade e velocidade); tudo puxa dele.
- **O multiplicador do `SynapseTier` (×4 por tier) vale para máquinas e geradores.** Cada sistema pode ter a **própria tabela por tier**, em config, quando a curva dele precisa ser outra (axons de energia, axons de item etc.). Não forçar todos na mesma curva.
- **Conduits de tiers diferentes:** conduits do mesmo tipo e de tiers diferentes **não se conectam**; cada tier é uma rede própria. Um bundle tem só um tier por tipo: colocar outro tier substitui o atual e devolve o antigo ao jogador.

### Energy Axons por tier
- Sparking, Pulsing, Surging, Cascading e Epiphanic (só criativo, capacidade ilimitada).
- Upgrade: rende sempre 8. Pulsing: 8 axons Sparking + 1 Engram. Surging e Cascading: 6 axons do tier anterior + 2 Synaptic Copper + 1 Engram do novo tier. Vale também para os item axons.
- **Curva própria** (config `conduit.energy.rates.<tier>`), por conexão, não o ×4 do tier: Sparking 1.000, Pulsing 10.000, Surging 100.000, Cascading 1.000.000 FE/t; Epiphanic ilimitado. O fim do jogo gera milhões de FE/t.

### Geradores com tier
- Cada um tem tiers Sparking → Cascading + Epiphanic (só criativo). O **Simple Generator continua sem tier**.
- Receita: Sparking com materiais base + Sparking Engram; os demais, o gerador anterior + 4 Engrams do novo tier + 4 Synaptic Copper.
- O tier multiplica rendimento, limite de geração por tick e buffer. **Alcances, dano e número de alvos não escalam.** Os valores base ficam na config (`generators.*`).
- **Sculk Transducer:** vibrações do sistema vanilla, raio do sculk sensor; FE conforme a frequência (1 a 15), com teto por tick; a mesma posição de origem rende cada vez menos por um tempo.
- **Nerve Siphon:** dano leve periódico em mobs num raio, FE proporcional à vida máxima. Não afeta jogadores, bosses (`synapse:nerve_siphon_immune`: `c:bosses`, Warden, Elder Guardian), mobs domesticados ou com nametag. Mortes por ele dão loot e XP.
- **Engram Burner:** frascos de XP e orbs próximas; deixado pronto para XP líquido (tag `c:`) quando existirem os fluid conduits.
- **A lista de geradores ainda vai crescer: não criar outros sem decisão minha.**

#### Geradores futuros (registrados, NÃO implementar antes da etapa deles)
- **Ion Gradient Cell:** gera energia com Sodium Solution × Potassium Solution (sal pela tag `c:dusts/salt`; potássio de kelp/plantas); produz Depleted Brine, que precisa ser separada de volta numa máquina (gastando energia), num ciclo de reciclagem com lucro líquido. Depende de máquinas de processamento e fluid conduits.
- **Action Potential Reactor:** multibloco de fim de jogo com Glutamate (excitatório, combustível) × GABA (inibitório, regulador). Inibitório demais derruba a geração; excitatório demais causa "convulsão": sobrecarga, dano e, no limite, explosão.

### Minérios e Engrams
- Um minério por tier, cada um num lugar mais difícil. Os nomes seguem o caminho de um sinal no neurônio: **dendrito → axônio → mielina → córtex**.

| Tier | Minério / bruto | Onde | Altura | Frequência | Picareta mínima |
| --- | --- | --- | --- | --- | --- |
| Sparking | Dendrite Ore / Raw Dendrite | Overworld, em pedra | Y 0 a 80 | comum (como cobre) | pedra |
| Pulsing | Axonite Ore / Raw Axonite | Overworld, em deepslate | Y -64 a 0 | média (como ouro) | ferro |
| Surging | Myelite Ore / Raw Myelite | Nether, em netherrack | toda | média-rara | diamante |
| Cascading | Cortexite Ore / Raw Cortexite | End, só nas ilhas externas | toda | rara | netherite |
| Tempest | futuro (só pela Abyssal Phagocyte, Etapa 23) | | | | |

- Fonte única no código: `worldgen/SynapseOre`.
- O minério dropa o bruto (com Fortune) e, com silk touch, o próprio minério.
- O bruto **não tem receita de fundição**: só é usado energizado na Resonance Chamber (e nas receitas do tier zero). 9 brutos ↔ 1 bloco de bruto, que pede a mesma picareta do minério.
- Cadeia de cada tier: minerar o minério → material bruto → energizar na Resonance Chamber → **Engram do tier**.
- Os cristais de tier se chamam **Engrams** (Sparking, Pulsing, Surging e Cascading Engram) e são o material central das receitas de cada tier. Tags `c:gems/<tier>_engram`.
- **Tier zero:** o material bruto do minério Sparking é o início da cadeia, usado para montar a primeira câmara.
- **All The Ores:** TODAS as receitas usam tags comuns (`c:ingots/...`, `c:ores/...`, `c:raw_materials/...`). Os minérios do Synapse também são registrados nas tags `c:` correspondentes.
- Não criar metais comuns (estanho, chumbo, prata etc.): eles vêm do ATO ou de outros mods pelas tags.

### Resonance Chamber (multibloco de energização)
- **Estrutura:** o **Resonator Core** no centro e 4 colunas de 3 **Resonance Pylons**, a 2 blocos dele nas direções cardeais (área 5x5), com a base no nível do Core.
- Tiers misturados formam a câmara, mas vale o **menor** tier entre os pilares. A GUI mostra o tier efetivo e a coluna que limita; incompleta, diz o que falta em cada coluna.
- A estrutura só é relida quando um bloco dela muda, nunca por tick.
- Pilares com neon emissivo na cor do tier, mais forte com a câmara trabalhando.
- O Core recebe FE por qualquer face e tem buffer próprio. Itens pela GUI e por automação: entram só ingredientes válidos e sai só o resultado.
- Faltando energia o processo fica mais lento; nada trava nem perde progresso.
- Receitas por `RecipeType` próprio (`synapse:resonance`) e datagen; FE e tempo mínimo por tier ficam na config:

| Resultado | Ingredientes | FE | Tempo mínimo | Câmara mínima |
| --- | --- | --- | --- | --- |
| Sparking Engram | Raw Dendrite | 20.000 | 200 ticks | Sparking |
| Pulsing Engram | Raw Axonite + Sparking Engram | 100.000 | 300 ticks | Pulsing |
| Surging Engram | Raw Myelite + Pulsing Engram | 500.000 | 400 ticks | Surging |
| Cascading Engram | Raw Cortexite + Surging Engram | 2.500.000 | 600 ticks | Cascading |

- **Primeira câmara:** pilares Sparking feitos de Raw Dendrite; Resonator Core de Raw Dendrite + ferro + redstone (tags `c:`).
- **Trava de progressão:** do Pulsing em diante, os pilares de um tier são feitos com 3 Engrams do tier anterior + 2 Neural Steel. Não dá para pular tier.

### Synaptic Wrench
- A chave inglesa do mod se chama **Synaptic Wrench** e entra também na tag `c:tools/wrench`.

### Regra de drop (máquinas E conduits)
- **Com a Synaptic Wrench ou com silk touch:** o bloco mantém a energia armazenada e as configurações (lados/modos), via data components.
  - A wrench manda o bloco direto para o inventário.
  - O silk touch dropa o bloco no chão.
- **Sem nenhum dos dois:** um bloco com tier dropa **1 unidade do material principal da própria receita**, nunca algo mais valioso que o bloco (pilar Sparking → Raw Dendrite; pilar Pulsing → Sparking Engram; gerador ou máquina de processamento → Engram do próprio tier). Fonte única: `datagen/MainMaterial`.
  - **Axons sempre dropam a si mesmos** (baratos e feitos em lote; dropar Engram seria exploit).
  - Blocos **sem tier** (Simple Generator, Resonator Core) dropam a si mesmos. Os Epiphanic, que não têm receita, também.
- Os **augments** viajam com a máquina (wrench e silk touch), assim como o estresse; sem ferramenta, caem como item.
- **Upgrade de tier na bancada não perde nada:** o resultado herda todos os data components da máquina usada (energia, augments, estresse, lados/redstone, nome). Toda receita de upgrade de máquina ou gerador usa `synapse:machine_upgrade` (`MachineUpgradeRecipe`). O Resonator Core não tem upgrade.
- O inventário de itens **sempre** cai no chão, em todos os casos. Isso inclui os **Receptors** das faces de um item axon: eles nunca viajam com a configuração da wrench ou do silk touch.

### Conduits (estilo Ender IO)
- Um bloco de conduit (**bundle**) com vários tipos ao mesmo tempo; cada tipo tem sua rede independente.
- 6 tipos: **energy** (FE), **fluid**, **gas**, **item**, **system** (rede estilo AE2, futura) e **automation** (sinal/redstone).
- No máximo **4 tipos por bundle** (configurável, padrão 4). É uma restrição de gameplay.
- Conduits têm tiers (os mesmos de máquinas, incluindo o criativo), que alteram capacidade e velocidade.
- Cada tipo forma uma **rede em grafo**, sobre uma infraestrutura genérica reutilizável (`ConduitNetwork`/`ConduitGraph`): recálculo ao colocar/quebrar, save/load e cache das capabilities dos vizinhos com `BlockCapabilityCache`.
- **Energy axon só recebe energia:** não puxa sozinho. Puxar de faces específicas vem com o modo input da 2c.
- Por face: conectar/desconectar com a Synaptic Wrench; modo input/output/ambos/desabilitado; canais por cor; GUI de configuração.
  - Mão vazia + clique direito abre a GUI da face. Um braço vale pela face dele; o centro, pela face clicada.
  - Wrench sem shift desliga a conexão ou a religa no automático; entre dois conduits, os dois lados mudam juntos. Wrench com shift retira **só o conduit apontado** (com a configuração e os Receptors); o bloco só some quando era o último.
  - **Automático** (padrão): puxa de quem não pode receber (input) e entrega a quem pode, inclusive baterias (output). O que o vizinho empurrar é sempre aceito; só um modo escolhido na GUI recusa. O Mekanism diz poder receber em todas as faces, então os blocos dele ficam como output.
  - **Ambos:** o que entra por uma face "ambos" não sai por outra face "ambos".
  - Canais: as 16 cores de corante, padrão branco. A configuração usa as direções do mundo e vai no item (wrench e silk touch).
- Renderização dinâmica com modelo baked + `ModelData` (cada tipo com posição fixa no bundle, conexões por face). A posição vem do `ConduitKind` e **não depende do que mais há no bundle**: assim os braços de bundles vizinhos sempre se alinham. Dois tipos que dividem um bundle precisam diferir em ≥ 4 px em dois eixos. Energy fica no centro; item, em (+4, +4, 0) px. Guia principal: Ender IO 1.21.1 em `referencias/`.
- **Gás:** o NeoForge não tem capability de gás. Criar uma `BlockCapability` própria do Synapse, sem depender do Mekanism. Compatibilidade com químicos do Mekanism só no futuro e só quando eu pedir.

### Item Axons (Etapa 6)
- Tiers Sparking, Pulsing, Surging, Cascading e Epiphanic (só criativo, ilimitado). Mesmas regras dos energy axons: tiers diferentes não se conectam, colocar outro tier substitui e devolve o antigo, **sempre dropam a si mesmos**.
- **Curva própria** (config `conduit.item.rates.<tier>`), em itens por segundo **por face de input** (e por face de output): 4 / 16 / 64 / 256. O crédito é contado em inteiros (1/20 de item por tick), então o ritmo é exato.
- Receitas: Sparking = Raw Dendrite + ferro + funil (rende 8); os demais, como os energy axons.
- **Transporte instantâneo, sem buffer:** o item só sai da origem se um destino já o aceitou na simulação; a sobra volta à origem, e só em último caso cai no chão. O bundle **não expõe capability de itens**.
- **Modos:** input **extrai** do inventário vizinho; output **entrega**; both faz as duas coisas, mas não troca itens com a própria face nem com outra face both (senão dois baús trocariam itens para sempre). O **automático só entrega** (nada é tirado sem a face estar em input ou both). Só entre faces do mesmo canal de cor.
- **Distribuição** (por face de input): *Round-robin* (padrão, reparte igualmente, a sobra gira) ou *Nearest first* (enche o destino mais próximo, em axons de distância, antes do próximo). Vale entre destinos de mesma prioridade.
- **Prioridade** (por face de output, padrão 0, de -999 a 999): maior recebe primeiro. Não há modo de "sobra"/overflow.
- **Redstone** (por face de input): sempre, só com sinal, só sem sinal, nunca. O sinal é o do bundle.
- **Receptors** (filtros), num slot da face (input ou output), configurados pela GUI do próprio item (clique direito com ele na mão):
  - *Basic Receptor:* whitelist ou blacklist, 9 itens (compara só o item). Receita: pepita de ferro + vidraça + Raw Dendrite.
  - *Advanced Receptor:* whitelist ou blacklist, 18 entradas, itens ou **tags** (mão vazia + botão direito numa entrada cicla item → tags do item), e opção de considerar ou ignorar os componentes. Receita: Basic Receptor + Sparking Engram + redstone + ouro.
  - Whitelist vazia não deixa nada passar; blacklist vazia deixa tudo.
- Visual: núcleo em **linha tracejada** neon na cor do tier, com textura animada (`.mcmeta`), sem renderização dinâmica.

### Lados e redstone das máquinas (Etapa 7)
- Cada face de máquina ou gerador tem um modo por recurso (energia e itens). As faces são **relativas à frente** (frente, trás, esquerda, direita, cima, baixo; esquerda é a de quem olha para a frente), e a configuração gira com o bloco. Os conduits, ao contrário, usam direções do mundo.
- Cada máquina só oferece os modos que fazem algo; o primeiro é o padrão:

| Máquina | Energia | Itens |
| --- | --- | --- |
| Geradores com tier | output, desligado | (sem slot) |
| Engram Burner | output, desligado | input, desligado |
| Simple Generator | output, desligado | both, input, output, desligado |
| Resonator Core | input, desligado | both, input, output, desligado |
| Máquinas de processamento | input, desligado (Epiphanic: sem energia) | both, input, output, desligado |

- Simple Generator em **both** por padrão: entra combustível e a automação tira o que sobra dele (balde vazio); combustível nunca sai.
- Face desligada não expõe capability (axons e funis soltam a conexão).
- **Sem limite próprio de transferência:** quem limita é **só o axon**. As máquinas aceitam energia até encher o buffer; os geradores empurram até esvaziá-lo, repartindo igualmente entre os vizinhos que aceitam. O teto de **geração** por tick (Sculk Transducer, Engram Burner) continua.
- **Auto-eject** por face (só onde o modo de itens entrega): a máquina empurra tudo o que estiver pronto, sem limite por tick. Um item axon não aceita itens empurrados: ele puxa pela face em input, na velocidade dele.
- **Redstone** por máquina: sempre, com sinal, sem sinal, nunca. Trava **só a geração ou o processamento**, sem perder progresso nem combustível; a energia guardada continua saindo.
- **GUI:** aba à esquerda (botão S) com o cubo aberto. Clique troca o modo; botão direito liga o auto-eject. Cores: azul input, laranja output, verde both, cinza desligado.
- **No mundo:** só com a Synaptic Wrench na mão e **só na máquina apontada**; metade de cima de cada face = energia, metade de baixo = itens (máquina com um recurso só pinta a face inteira).
- A configuração vai no item pela wrench e pelo silk touch (`machine_config`).

### Máquinas de processamento (Etapa 8)
- Tiers Sparking → Cascading + Epiphanic (só criativo). A lista é o enum `ProcessingMachine`.

| Máquina | Função | FE | Ticks |
| --- | --- | --- | --- |
| Mitosis Chamber | 1 minério ou bruto → 2 dusts | 4.000 | 200 |
| Lysis Mill | cobble → gravel → sand, blocos em pó | 2.000 | 100 |
| Catalyst Furnace | receitas de fornalha (sem XP), inclusive dust → lingote | 4.000 | o da receita |
| Synthesis Matrix | 2 ou 3 entradas → liga | 12.000 | 300 |

- Os valores acima são por operação, no Sparking. **Curva própria** (config `processing.tiers.<tier>`), não o ×4:

| Tier | Slots paralelos | Velocidade | FE por operação |
| --- | --- | --- | --- |
| Sparking | 1 | ×1 | 100% |
| Pulsing | 3 | ×2 | 150% |
| Surging | 5 | ×4 | 200% |
| Cascading | 7 | ×8 | 300% |
| Epiphanic | 9 | 1 tick por operação | grátis, sem buffer |

- O buffer (40.000 FE) segue o ×4 do tier. O número de slots é fixo no código, porque define o inventário.
- Cada slot paralelo tem entradas, saída e progresso próprios. Ingredientes iguais são **repartidos em doses completas** entre os slots (`LaneBalancer`).
- Receitas por `RecipeType` próprio (`synapse:<máquina>`) e datagen. O resultado pode ser um item ou uma **tag**; com vários mods na tag, vale `processing.preferredMods` (All The Ores antes do Mekanism).
- Crafting: Sparking = 1 Sparking Engram + ferro + redstone + bloco central (pistão, rebolo, fornalha, alto-forno), **sem liga**. Os demais = máquina anterior + 2 Engrams do novo tier + 4 Neural Steel; a Catalyst Furnace Cascading usa 4 Cortical Alloy.

#### Reuptake e receitas reversíveis
- Uma receita que outra desfaz sem perda (bloco ↔ pó, arenito, lã) é marcada `reversible` no JSON, e o **Reuptake a ignora**; senão a ida e a volta criariam itens.
- As de fornalha não têm esse campo: valem as da tag de item `synapse:reversible_smelting` (ingrediente ou resultado). Inclui `c:dusts`, porque outros mods moem lingotes de volta em dust.
- O GameTest `ReuptakeCycleGameTests` procura ciclos A → B → A lucrativos em todas as receitas carregadas. **Se uma receita nova o fizer falhar, marcar a receita**, não afrouxar o teste. Ele não enxerga receitas de outros mods que não usam a interface do vanilla (ex.: as máquinas do Mekanism).

#### Multiplicação de minério
- **×2** hoje: minério ou bruto → 2 dusts → 2 lingotes. **Futuro (NÃO implementar antes):** ×3 com fluidos (Etapa 13) e ×4 com gás (Etapa 17).
- Os minérios do Synapse **não se multiplicam**: só vão para a Resonance Chamber.
- Dusts próprios só de **ferro, ouro e cobre**. Os demais metais usam receitas condicionais (`c:ores/x` ou `c:raw_materials/x`, e `c:dusts/x`) que produzem o dust de outro mod.

### Ligas
- Feitas **só na Synthesis Matrix**, nunca em crafting (na bancada, só 9 lingotes ↔ 1 bloco). Tags `c:ingots/<liga>` e `c:storage_blocks/<liga>`.

| Liga | Mistura (rende 2) | Função |
| --- | --- | --- |
| Synaptic Copper | 2 cobre + 1 Raw Dendrite | condução: axons altos, geradores, partes elétricas |
| Neural Steel | 2 ferro + 2 carvão mineral + 1 Raw Axonite | estrutura: máquinas, pilares, multiblocos |
| Ionic Bronze | 3 cobre + 1 ouro (ou 1 estanho, se existir) + 1 Raw Myelite | fluidos e químicos (ainda sem uso) |
| Cortical Alloy | 1 netherite scrap + 2 ouro + 1 Raw Cortexite | calor: Catalyst Furnace Cascading, futuros reator e cooling |

- **Novas ligas só com decisão minha.** Uma liga nova é uma entrada em `SynapseAlloy` e a mistura em `datagen/ProcessingRecipes`.
- **Nenhuma mistura pode ser parte de outra** (um GameTest confere): a menor começaria antes de o último ingrediente da maior chegar. Por isso o aço usa carvão **vegetal** e o bronze sai de **dusts**.
- Compatibilidade condicional: bronze, aço, electrum, invar, constantan e brass, quando as tags existem.

### Augments (Etapa 9)
- Itens em slots dedicados: Sparking 1, Pulsing 2, Surging 3, Cascading 4, Epiphanic 4. Blocos sem tier: nenhum. Exceção: no **Resonator Core** os slots ativos seguem o tier efetivo da câmara (nenhum se incompleta); o excedente fica inativo, sem ser ejetado, e a energia extra do Capacity fica guardada.
- **Um slot por tipo**, até 8 unidades, com retorno decrescente: 24 / 43 / 59 / 71 / 81 / 89 / 95 / 100% do efeito máximo. Um augment só entra onde funciona. **Painless e Frenzy** não convivem.
- Máximos em config (`augments.*`). Efeito de 1 → 8 unidades:

| Augment | Efeito | Onde |
| --- | --- | --- |
| Speed | velocidade ×1,5 → ×3; FE por operação ×1,24 → ×2 | processamento |
| Efficiency | FE por operação -19% → -80% (multiplica com o Speed) | processamento |
| Capacity | buffer ×2,7 → ×8; ao retirar, a energia que não cabe se perde | tudo que tem energia e tier, e o Core |
| Reuptake | 6% → 25% de chance de poupar 1 unidade de um ingrediente | processamento |
| Hyperexcitation | velocidade ×2 → ×5, sem FE extra; acumula estresse | processamento |
| Coherence | FE da receita -14% → -60%; tempo mínimo igual | Resonator Core |
| Echo Amplifier | raio 8 → 10 a 16 (teto do vanilla) | Sculk Transducer |
| Painless | sem dano; gera 30% → 60% | Nerve Siphon |
| Frenzy | dano ×1,7 → ×4; energia ×1,4 → ×2,5 | Nerve Siphon |
| Memory Compression | FE por XP +24% → +100%; não muda o teto de FE/t | Engram Burner |

- **Reuptake a 25%** é de propósito: o minério ×2 rende ×2,67 e não passa do futuro ×3.
- **Estresse:** trabalhando sem parar, chega ao limite em 125 s → 30 s; a máquina desliga por 60 s, sem perder progresso. Parada antes disso, zera em 30 s. Tirar o augment ou a máquina não zera o estresse.
- **Epiphanic:** as máquinas de processamento só aceitam Reuptake; os geradores não aceitam Capacity.
- Invisíveis à automação. **Sem receitas por enquanto** (só criativo e JEI): vou decidir depois.
- GUI: aba à direita (botão A), com o efeito atual de cada slot e a barra de estresse. O tooltip do item mostra o efeito pela quantidade na pilha.
- Onde cada um funciona: `MachineBlock.supportedAugments`.
- **Futuros (NÃO implementar antes da etapa):**
  - Phagocyte (Etapa 11): Silk Touch, Fortune I/II/III e **Lysosome** (blocos indesejados são digeridos e viram um pouco de energia).
  - Plasticidade (Etapa 12): **Long-Term Memory** (lembra a aceleração de até 3 receitas) e **Neurogenic** (aprende mais rápido).

### Estilo visual
- Limpo/clean: carcaças em grafite ou branco fosco, detalhes em neon **emissivo** (brilham no escuro, via `neoforge_data`/`block_light` no modelo).
- **Cor do neon = tier** (as cores do `SynapseTier`).
- O **tipo de conduit** é identificado pelo formato do núcleo:

| Tipo | Núcleo |
| --- | --- |
| energy | linha neon contínua |
| item | linha tracejada |
| fluid | tubo translúcido mostrando o líquido |
| gas | tubo translúcido com brilho difuso |
| automation | linha fina com pontos piscando |
| system | duas linhas finas paralelas (barramento) |

- **Máquinas:** neon forte quando trabalhando, fraco ou apagado quando paradas.
- **Simple Generator pausado** (buffer cheio): o bloco continua aceso; no visual neon, o estado pausado tem neon mais fraco.

## Conteúdo futuro (decidido, NÃO implementar antes da etapa de cada um)

### Phagocyte (mineradora, Etapa 11)
- Minera uma área abaixo dela até a bedrock. Áreas alinhadas a chunks, ajustáveis na GUI até o máximo do tier:

| Tier | Área máxima | Velocidade | Consumo (sem upgrades) |
| --- | --- | --- | --- |
| Sparking | 32×32 (4 chunks) | 3 blocos/s | 150 FE/t |
| Pulsing | 64×64 (16 chunks) | 12 blocos/s | 600 FE/t |
| Surging | 128×128 (64 chunks) | 48 blocos/s | 2.400 FE/t |
| Cascading | 256×256 (256 chunks) | 192 blocos/s | 9.600 FE/t |
| Epiphanic (só criativo) | 512×512 (1.024 chunks) | 768 blocos/s | 0 FE |

- Área e velocidade crescem ×4 juntas **de propósito**: todos os tiers levam cerca de 12 horas na área máxima, e o tier maior cobre mais terreno.
- **Nenhum tier é instantâneo.** Limite de blocos por tick em config, como proteção contra lag.
- **Performance:** carrega só os chunks que está minerando no momento (avança por chunk e libera os já concluídos), nunca a área inteira. Os itens minerados vão direto para o inventário interno (nunca dropados no mundo) e saem pelos lados configurados.
- **Energia:** custo **fixo por bloco quebrado**, igual em todos os tiers não criativos (base 1.000 FE/bloco, em config).
- **Dois modos:** *Escavação* (remove tudo, estilo quarry) e *Seletivo* (minera só o que passa nos Receptors e deixa o terreno intacto; blocos pulados não custam tempo nem energia). O Seletivo tem limite próprio, em config, de blocos **verificados** por tick.
- **Líquidos:** até a Etapa 13, remove as fontes de líquido sem coletar e sem custo de energia. A partir da Etapa 13, coleta os líquidos num tanque interno, que sai pelos lados.
- **Upgrades:** Efficiency reduz o custo por bloco (empilhável, com limite; ex.: -20% cada, até -80%). Silk Touch e Fortune aumentam o custo por bloco (ex.: Silk ×2, Fortune III ×3).

### Abyssal Phagocyte (multibloco de fim de jogo, Etapa 23)
- Perfura abaixo da bedrock e extrai o minério Tempest de veios que não existem no mundo normal.
- Consumo de energia altíssimo: exige Ion Gradient Cell ou Action Potential Reactor.
- É a **única fonte de Tempest** e é o que torna o tier Tempest jogável.

### Energia nuclear (Etapas 18 a 20)
- **Reator de fissão** (multibloco, Etapa 18): combustível de urânio pela tag `c:ingots/uranium` (compatível com All The Ores); produz vapor.
- **Turbina** (multibloco, Etapa 19): vapor do reator → FE.
- **Reator de fusão** (fim de jogo, Etapa 20).
- Com o que normalmente acompanha: resfriamento, lixo nuclear e risco de derretimento.
- Nomes e detalhes são decididos no plano de cada etapa.

### Outras decisões
- **Gás** (Etapa 17): a etapa inclui a máquina que produz o gás; qual gás e qual máquina, no plano dela.
- **Synaptic Vesicle** (Etapa 10): bateria com tiers. **Tanques de fluido** (Etapa 13), também com tiers.
- **Plasticidade sináptica** (Etapa 12): a máquina que repete a mesma receita fica mais rápida, até um limite; "esquece" ao trocar de receita.
- **Neuron Gates** (Etapa 15): lógica de redstone em que cada entrada tem um peso e a saída só liga acima de um limiar.
- **Ranvier Nodes** (Etapa 16): âncoras de teleporte, com um cajado (**Saltatory Staff**) para pular entre elas, gastando energia.
- **Dendritic Spreader** (Etapa 16): espalha energia sem cabo para máquinas num raio pequeno.
- **Neurogenesis** (Etapa 21): bloco que cultiva os materiais orgânicos do mod (cadeias biológicas do Action Potential Reactor) com fertilizante e energia.
- **Neural Exosuit** (Etapa 24): armadura movida a FE com módulos (ex.: visão noturna, jetpack). O **Reflex Arc** (defesa automática) existe só como upgrade caro da armadura, **nunca como bloco de defesa de base**.
- **Ferramentas movidas a FE** (Etapa 25), no estilo Draconic Evolution/Mekanism.
- Nada que se misture com a fase AE2 (itens sem fio, painel central da base etc.) entra fora dela.
- Bem no futuro: **The Mindscape** (dimensão própria) e um boss.

## Ideias em aberto (NÃO implementar sem decisão minha)
- Resonance Pylon Epiphanic (não existe hoje).
- Fase AE2: rede **system** como um computador/servidor de estilo real (HD, SSD, RAM, CPU e GPU limitando a rede; calor exigindo cooling pelo fluid conduit). Falta decidir se os nomes têm toque neural ou são de hardware literal.
- Rede system com largura de banda em vez dos canais do AE2; nós que amplificam ou roteiam o sinal.
- Rede system consumindo FE por nó.
- Falhas: sobrecarga e superaquecimento.

### Thalamus (central de augments, fase AE2)
- Multibloco central ao qual as máquinas se conectam pela rede **system** (axon System). A rede system é **uma só**, com "serviços" diferentes plugados nela (armazenamento/terminal estilo AE2, Thalamus etc.), sem cabos separados para cada coisa.
- Os bônus gerais vêm de multiblocos "regiões do cérebro" ligados ao Thalamus, um por tipo:

| Região | Bônus |
| --- | --- |
| Motor Cortex | velocidade |
| Hippocampus | capacidade |
| Prefrontal Cortex | eficiência |

- Cada região é feita de um tipo de bloco próprio, e itens específicos colocados dentro definem a força do bônus. Estrutura maior e itens melhores = bônus maior para **todas** as máquinas conectadas.
- **Equilíbrio:** consumo de energia proporcional ao número de máquinas conectadas e/ou limite de conexões, que outro multibloco, o **Corpus Callosum**, aumenta.
- **Augments locais:** quando o Thalamus existir, os de Speed, Efficiency e Capacity deixam de existir (o bônus geral vem só do Thalamus, para não acumular as duas fontes). Os específicos continuam locais: Reuptake, Hyperexcitation, Coherence, Echo Amplifier, Painless, Frenzy, Memory Compression, Silk Touch, Fortune, Lysosome, Long-Term Memory e Neurogenic.
- **Migração:** o plano da fase AE2 deve prever os mundos existentes (ex.: augments locais removidos viram um item de reembolso).

## Convenções
- Código e nomes em **inglês**; comentários e commits podem ser em português.
- IDs de registro em `snake_case` (`simple_generator`, `energy_conduit`).
- Toda string visível ao jogador vai pro lang via datagen. **Só `en_us`**; não criar outros idiomas por enquanto.
- Assets (texturas) em `src/main/resources/assets/synapse/textures/`. Se faltar textura, use placeholder simples e anote no TODO, sem bloquear a tarefa.
- Commits pequenos e por feature, mensagem no formato `feat: ...`, `fix: ...`, `refactor: ...`.
- **Versão** (`mod_version` em `gradle.properties`): `0.1.0` com as Etapas 0 e 1; sobe o **minor** a cada etapa concluída. A Etapa 2 conta como uma só: sobe para `0.2.0` ao concluir a **2c**, não a cada subetapa.
- Fim de linha controlado pelo `.gitattributes`: LF em tudo (inclusive `gradlew`), CRLF em `*.bat`/`*.cmd`.

## Fluxo de trabalho
- **Compilar:** `./gradlew build`
- **Rodar o jogo:** `./gradlew runClient`
- **Gerar dados:** `./gradlew runData`. Rodar sempre que mexer em receitas, modelos, loot, tags ou lang.
- **GameTests:** `./gradlew runGameTestServer`. Sobe um servidor sem interface, roda os testes de `src/gametest/` e fecha; código de saída 0 significa que todos passaram. Usa a pasta `run-gametest/` (não toca em `run/`) e blocos do Mekanism, que vêm pelo `localRuntime`. O `build` compila os testes, mas não os roda. A estrutura vazia usada como template fica em `src/gametest/resources/data/synapse/structure/`.
- **Crash ou bug:** ler `run/logs/latest.log` (e `run/crash-reports/` se houver; o ModDevGradle usa `run/`, não `runs/client/`) **antes** de propor correção. Citar a linha do stack trace relevante.
- Antes de cada etapa do roadmap: apresentar um **plano curto** (arquivos a criar/alterar) e esperar meu ok.
- Ao terminar uma etapa: rodar `runData`, `build` e os GameTests (`runGameTestServer`), listar o que testar no jogo e **parar**. Não emendar a próxima etapa sozinho.
- Mudanças relevantes devem ser registradas no meu vault Obsidian, em `segundo-cerebro/Projetos/Apps/Synapse/` (`Visao-Geral`, `Arquitetura`, `Decisoes`, `Log-de-Mudancas`). Seguir o `CONVENCOES.md` do vault. Caminho: `C:\Users\User\Documents\Projetos\segundo-cerebro` (Windows) ou `~/Projetos/segundo-cerebro` (Linux).

## Mods de ambiente de dev (só `localRuntime`)
Carregam no `runClient`/`runData` para testar compatibilidade. Versões em `gradle.properties`.

| Mod | Coordenada no `build.gradle` | Origem |
| --- | --- | --- |
| JEI 19.64.0.455 | `maven.modrinth:jei:${jei_version_id}` | Modrinth Maven |
| Mekanism 10.7.19.85 | `maven.modrinth:mekanism:${mekanism_version_id}` | Modrinth Maven |
| All The Ores 3.2.0 (AllTheMods) | `curse.maven:ato-405593:${alltheores_file_id}` | CurseMaven |

- Eles **não entram** no `neoforge.mods.toml`, no jar nem no POM, e o código do Synapse **não usa** as APIs deles. Exceção: o plugin opcional do JEI (`client/jei`), com o JEI também em `compileOnly`.
- No Modrinth, usar o **ID da versão**: o mesmo número de versão existe para vários loaders.
- O "All The Ores" do Modrinth é outro projeto (um datapack); o oficial vem do CurseForge.

## Referências (somente leitura)
Clonados em `./referencias/` (dentro do projeto, ignorados pelo git; não fazem parte do código, nunca editar). Todos em Minecraft 1.21.1:
- `referencias/Mekanism` (branch `1.21.x`, Mekanism 10.7.x): energia, máquinas, upgrades
- `referencias/EnderIO` (branch `1.21.1`): conduits, máquinas, GUI
- `referencias/Applied-Energistics-2` (branch `1.21.1`): para a fase de logística
- MDK / exemplos do NeoForge: não clonado; o MDK-1.21.1-ModDevGradle foi usado como base do projeto

Use-os para **confirmar como a API é usada na prática**. Não copie classes inteiras: entenda o padrão e escreva uma versão enxuta.

Ao reclonar, conferir `minecraft_version=1.21.1` no `gradle.properties` (no EnderIO está em `gradle/libs.versions.toml`).

## JDK
Java 21 obrigatório. Se o `java` do PATH não for o 21, definir `JAVA_HOME` (ex.: Temurin 21 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`) antes de rodar o Gradle.

## Roadmap
> Ordem aprovada em 2026-11-30. Os dois geradores futuros entraram em 2026-12-09. Da Etapa 9 em diante, refeita em 2026-12-29.

- [x] **Etapa 0:** setup do MDK, mod id, `build` e `runClient` funcionando
- [x] **Etapa 1:** base de máquina (`MachineBlockEntity`, menu e tela genéricos) + **Simple Generator** (queima combustível → FE, GUI com barra de energia e de queima)
- [x] **Etapa 2a:** framework de conduits (bundle, grafo genérico, save/load, sync) + **energy conduit**. Inclui a definição do enum de tiers (só os dados), para o conduit já nascer puxando dele.
- [x] **Etapa 2b:** renderização do bundle + **Synaptic Wrench** (retirada com dados preservados e silk touch). Até a Etapa 5, quebrar sem ferramenta dropa o próprio bloco (provisório).
- [x] **Etapa 2c:** GUI de configuração por face
- [x] **Etapa 3:** sistema de tiers completo (cores, multiplicadores) + minérios Sparking, Pulsing, Surging e Cascading (worldgen + tags `c:`). Inclui as receitas do Sparking Energy Axon (Sparking bruto) e da Synaptic Wrench (ferro + Sparking bruto), por tags `c:`.
- [x] **Etapa 4:** **Resonance Chamber** + Engrams
- [x] **Etapa 5:** geradores novos por tier (nomes originais, a decidir comigo; o Simple Generator continua **sem tier**, é o gerador inicial), aplicar tiers aos conduits (inclui o Epiphanic; tiers diferentes não se conectam, ver Design: Tiers) e completar a regra de drop (material principal da receita, ver Design: Regra de drop)
- [x] **Etapa 6:** **item conduit**. **Antes dele:** colocar ou quebrar um conduit passa a recalcular só a rede afetada, não todas as redes da dimensão.
- [ ] **Etapa 7:** configuração de lados e redstone control das máquinas (reaproveita a GUI por face da 2c). Implementada na 0.7.0, **aguardando teste no jogo**.
- [ ] **Etapa 8:** máquinas de processamento, dusts e ligas. Implementada na 0.8.0, **aguardando teste no jogo** (junto com a 7).
- [ ] **Etapa 9:** augments e remoção dos limites próprios de transferência das máquinas. Implementada na 0.9.0, **aguardando teste no jogo** (junto com a 7 e a 8).
- [ ] **Etapa 9.5:** fundação visual: paleta fixa, templates de textura de carcaça com o neon em camada separada por tier e tema de GUI padronizado, aplicados ao que já existe. Só depois do teste conjunto das Etapas 7, 8 e 9.
- [ ] **Etapa 10:** **Synaptic Vesicle** (baterias)
- [ ] **Etapa 11:** **Phagocyte** (com upgrades de Silk Touch e Fortune)
- [ ] **Etapa 12:** plasticidade sináptica
- [ ] **Etapa 13:** **fluid conduit** + tanques + multiplicação de minério ×3
- [ ] **Etapa 14:** **Ion Gradient Cell**
- [ ] **Etapa 15:** **automation conduit** + Neuron Gates
- [ ] **Etapa 16:** Ranvier Nodes + Dendritic Spreader
- [ ] **Etapa 17:** **gas conduit** + capability de gás própria + máquina que produz o gás + multiplicação de minério ×4
- [ ] **Etapa 18:** **reator de fissão** (multibloco), com resfriamento, lixo nuclear e risco de derretimento
- [ ] **Etapa 19:** **turbina** (multibloco): vapor → FE
- [ ] **Etapa 20:** **reator de fusão** (fim de jogo)
- [ ] **Etapa 21:** Neurogenesis
- [ ] **Etapa 22:** **Action Potential Reactor** (multibloco de fim de jogo)
- [ ] **Etapa 23:** **Abyssal Phagocyte** + tier Tempest jogável (Engram, pilares, axons e máquinas Tempest)
- [ ] **Etapa 24:** Neural Exosuit
- [ ] **Etapa 25:** ferramentas movidas a FE
- [ ] **Polimento visual completo** (antes da fase AE2)
- [ ] **Fase AE2 (não iniciar):** servidor de estilo real (HD, SSD, RAM, CPU, GPU, cooling) e rede system
- [ ] _Futuro (não iniciar):_ The Mindscape e boss

## Não fazer
- Não trocar versão do Minecraft, NeoForge, Java ou mappings.
- Não adicionar dependências de outros mods sem eu pedir. Exceção já aprovada: os mods de ambiente de dev em `localRuntime`. Compatibilidade vem via capabilities e tags padrão.
- Não implementar rede em grafo ou renderização complexa **antes da etapa do roadmap que as prevê**.
- Não implementar nada de "Ideias em aberto" sem decisão minha.
- Não deixar código morto, TODOs sem explicação ou classes "Utils" genéricas.
