# Perguntas em aberto

## Bloqueiam a Etapa 2a

- **A. Fontes de energia.** O conduit puxa energia sozinho dos vizinhos?
  - (recomendado) Não: só recebe o que a fonte empurra e entrega a quem aceita. Puxar chega na 2c, com o modo "input" por face.
  - Sim: puxa de qualquer vizinho que permita extração (risco de a energia ir e voltar entre armazenadores).
- **B. Nome e ID do item.** `sparking_energy_conduit` ("Sparking Energy Conduit") ou um nome temático, como `sparking_energy_axon` ("Sparking Energy Axon")? Trocar depois quebra os blocos já colocados.
- **C. Valores dos tiers e limite de transferência.** Proposta: multiplicador de capacidade e de velocidade ×1, ×4, ×16, ×64, ×256 e ilimitado; cores amarelo `#FFD54F`, rosa `#EC407A`, laranja `#FF7043`, ciano `#26C6DA`, índigo `#5C6BC0` e branco `#FFFFFF` (Sparking → Epiphanic). Energy conduit Sparking: 200 FE/t **por conexão** (a alternativa é um limite para a rede inteira).
- **D. Receita na 2a.** O Sparking bruto só existe na Etapa 3. Sem receita até lá (só criativo, recomendado) ou receita provisória com ferro e redstone (tags `c:`)?

## Não bloqueiam a 2a

1. **ID do gerador.** O nome exibido é "Simple Generator", mas o ID continua `basic_generator`. Renomeio para `simple_generator`? Hoje custa pouco; depois que houver mundos de verdade, quebra os blocos colocados.
2. **Dados preservados x inventário (2b).** Com a chave inglesa os dados são preservados, mas o conteúdo do inventário "sempre dropa". Confirma que a chave preserva energia e configuração, e que os itens caem no chão? Com silk touch, o bloco também mantém a energia?
3. **Versão nas etapas 2a/2b/2c.** Cada uma sobe o minor, ou a Etapa 2 sobe uma vez só? Sem resposta, a versão fica em 0.1.0.
4. **Bloco aceso com o buffer cheio.** Quando a queima pausa, o gerador continua aceso (a chama fica parada na GUI), o que evita piscar quando um consumidor puxa devagar. Prefere que ele apague enquanto estiver pausado?
5. **Tiers no gerador (Etapa 5).** O Simple Generator é um bloco sem tier. Na Etapa 5, "aplicar tiers ao gerador" significa criar geradores novos por tier e manter o Simple Generator sem tier?
6. **Mistura de tiers (Etapa 5).** Conduits do mesmo tipo e de tiers diferentes se conectam entre si?
