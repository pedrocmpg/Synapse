# TODO

- Texturas `simple_generator_{side,top,front,front_on}` em `src/main/resources/assets/synapse/textures/block/` são placeholders 16x16 gerados por código. Substituir por arte própria.
- A GUI (`MachineScreen` e `SimpleGeneratorScreen`) é desenhada com retângulos, sem textura. Trocar por textura de GUI quando houver arte.
- Simple Generator: ainda sem o visual neon. Quando tiver, o estado pausado (buffer cheio) usa neon mais fraco.
- Texturas `block/conduit_casing`, `block/conduit_neon` e `item/synaptic_wrench` são provisórias, geradas por código. O bundle e o item do axon não têm detalhes de conector nas pontas.
- Texturas `block/ore_dots`, `block/raw_block_{base,glow}` e `item/raw_material_{base,glow}` são provisórias: os 4 materiais têm o mesmo desenho e só mudam de cor.
- O bundle não mostra no mundo o modo nem o canal de cada face; só a GUI.
- Texturas `block/resonator_core_glow` e `item/engram_{base,glow}` são provisórias; o Core reaproveita a base do bloco de bruto e os pilares, as texturas do conduit.
- Não há Resonance Pylon Epiphanic (criativo); decidir se entra.
- Texturas `block/{sculk_transducer,nerve_siphon,engram_burner}_glow` são provisórias; os geradores com tier reaproveitam a base do bloco de bruto e não têm frente própria.
- A `GeneratorScreen` também é desenhada com retângulos, sem textura.
- Engram Burner: ligar o XP líquido (tag `c:experience`) em `burnExperience` quando existirem os fluid conduits (Etapa 10).
- Texturas `block/conduit_neon_dashed` (4 quadros animados) e `item/{basic,advanced}_receptor` são provisórias, geradas por código. O sprite tracejado é girado por face no `ConduitBundleModel`: conferir no jogo se os traços correm ao longo dos braços.
- A `ConduitFaceScreen` e a `ReceptorScreen` também são desenhadas com retângulos, sem textura.
- Decisão pendente: um gerador encostado num axon, em modo automático, entrega por dois caminhos (ele empurra e a rede puxa), até 2 × `maxOutput` por face. Proposta: um orçamento de extração por tick no `MachineEnergyStorage`.
- Item Axon: um baú duplo tem duas metades que o axon enxerga como inventários diferentes; uma face de input numa metade e uma de output na outra movem itens de uma metade para a outra. Não tratado.
