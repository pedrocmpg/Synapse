# Perguntas em aberto (Etapa 1)

1. **Extração pelo funil/cano.** O slot de combustível do gerador está exposto na capability `ItemHandler` em todos os lados, então um funil ao lado consegue tirar o combustível (e o balde vazio devolvido). Quer deixar o slot só de inserção? Isso entra na configuração de lados da Etapa 5, mas dá para fazer agora.
2. **Queima com o buffer quase cheio.** O gerador queima enquanto houver qualquer espaço no buffer e gera só o que cabe naquele tick, então perde alguns FE na borda. A alternativa é só gerar quando cabem os 40 FE inteiros. Qual prefere?
3. **Nome da pasta do AE2.** Mantive `referencias/Applied-Energistics-2` (na branch `1.21.1`) em vez de `AE2`, para não duplicar o clone. Tudo bem?
4. **Vault do Obsidian.** O CLAUDE.md pede para registrar mudanças relevantes no vault (Visão Geral, Arquitetura, Decisões, Log de Mudanças), mas `segundo-cerebro\Projetos` só tem `Apps`, `Interno` e `Sites-de-Clientes`, sem pasta do Synapse. Em qual pasta registro (crio `Apps\Synapse`?). As decisões a registrar já estão prontas: split de 16 bits do `ContainerData`, burn time como porcentagem, `BlockCapabilityCache` no `EnergyTransfer` e config lida só em runtime.
5. **Teste no jogo.** Não rodei o `runClient`: só `build` e `runData` passam. A GUI e o comportamento do gerador ainda precisam do seu teste (checklist na resposta).
6. **Mod version.** Deixei `mod_version=0.1.0` no `gradle.properties`. Confirma ou quer outra?
