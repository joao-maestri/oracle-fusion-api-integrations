package io.github.joaomaestri.fusion.exemplos;

import io.github.joaomaestri.fusion.FusionClient;
import io.github.joaomaestri.fusion.FusionConfig;

/** Lista fornecedores ativos com paginação automática e imprime em CSV. */
public class ListarFornecedores {
    public static void main(String[] args) {
        FusionClient client = new FusionClient(FusionConfig.fromEnv());
        System.out.println("SupplierId,Supplier,SupplierNumber");
        client.paginate("suppliers", "Status='ACTIVE'", "SupplierId,Supplier,SupplierNumber", 500, f ->
                System.out.println(f.path("SupplierId").asText() + ",\"" + f.path("Supplier").asText()
                        + "\"," + f.path("SupplierNumber").asText()));
    }
}
