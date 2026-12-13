package dev.pedrocmpg.synapse.gametest;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.network.ConduitGraph;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** O grafo recalcula só as redes afetadas por uma mudança; as outras continuam sendo o mesmo objeto. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ConduitGraphGameTests {
    private static final String TEMPLATE = "empty_9x4x9";

    @GameTest(template = TEMPLATE)
    public static void changesOnlyRecalculateTheAffectedNetworks(GameTestHelper helper) {
        AtomicInteger created = new AtomicInteger();
        ConduitGraph graph = new ConduitGraph(members -> {
            created.incrementAndGet();
            return new ConduitNetwork(helper.getLevel(), members);
        });
        // Duas linhas distantes: A em z=1 e B em z=7, com 5 nós cada.
        for (int x = 1; x <= 5; x++) {
            graph.add(pos(x, 1), 0, SynapseTier.SPARKING);
            graph.add(pos(x, 7), 0, SynapseTier.SPARKING);
        }
        ConduitNetwork a = graph.networkAt(pos(1, 1));
        ConduitNetwork b = graph.networkAt(pos(1, 7));
        helper.assertTrue(a != null && b != null && a != b && a.members().size() == 5 && b.members().size() == 5,
                "initial networks");
        helper.assertTrue(graph.networks().size() == 2 && created.get() == 2, "created " + created.get());

        // Um nó novo longe das duas redes cria só a rede dele.
        graph.add(pos(8, 4), 0, SynapseTier.SPARKING);
        ConduitNetwork alone = graph.networkAt(pos(8, 4));
        helper.assertTrue(graph.networkAt(pos(1, 1)) == a && graph.networkAt(pos(1, 7)) == b && alone != a
                && alone != b && created.get() == 3, "unrelated node touched other networks: " + created.get());

        // Quebrar o meio de A divide A em duas; B e a rede isolada continuam iguais.
        graph.remove(pos(3, 1));
        ConduitNetwork left = graph.networkAt(pos(1, 1));
        ConduitNetwork right = graph.networkAt(pos(5, 1));
        helper.assertTrue(left != a && right != a && left != right && left.members().size() == 2
                && right.members().size() == 2 && graph.networkAt(pos(3, 1)) == null, "split failed");
        helper.assertTrue(graph.networkAt(pos(1, 7)) == b && graph.networkAt(pos(8, 4)) == alone
                && created.get() == 5, "split touched other networks: " + created.get());

        // Recolocar junta as duas metades; B continua igual.
        graph.add(pos(3, 1), 0, SynapseTier.SPARKING);
        ConduitNetwork joined = graph.networkAt(pos(1, 1));
        helper.assertTrue(joined.members().size() == 5 && graph.networkAt(pos(5, 1)) == joined, "merge failed");
        helper.assertTrue(graph.networkAt(pos(1, 7)) == b && created.get() == 6,
                "merge touched other networks: " + created.get());

        // Um nó de outro tier encostado não junta nem refaz a rede vizinha.
        graph.add(pos(1, 2), 0, SynapseTier.PULSING);
        helper.assertTrue(graph.networkAt(pos(1, 1)) == joined && graph.networkAt(pos(1, 2)) != joined
                && created.get() == 7, "other tier touched the neighbour: " + created.get());

        // Fechar uma face (bit da direção) divide; reabrir junta.
        int blockedEast = 1 << Direction.EAST.ordinal();
        graph.add(pos(2, 7), blockedEast, SynapseTier.SPARKING);
        helper.assertTrue(graph.networkAt(pos(1, 7)).members().size() == 2
                && graph.networkAt(pos(3, 7)).members().size() == 3 && graph.networkAt(pos(1, 1)) == joined,
                "blocked face did not split");
        graph.add(pos(2, 7), 0, SynapseTier.SPARKING);
        helper.assertTrue(graph.networkAt(pos(1, 7)).members().size() == 5, "reopened face did not merge");

        // Uma mudança que não altera nada não refaz nenhuma rede.
        int before = created.get();
        graph.add(pos(2, 7), 0, SynapseTier.SPARKING);
        graph.networks();
        helper.assertTrue(created.get() == before, "a no-op change recreated networks");
        helper.succeed();
    }

    private static BlockPos pos(int x, int z) {
        return new BlockPos(x, 1, z);
    }
}
