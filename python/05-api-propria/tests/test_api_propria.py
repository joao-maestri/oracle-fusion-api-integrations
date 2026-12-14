import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from fusion_falso import FusionFalso, novo_client, subir  # noqa: E402

import importlib.util  # noqa: E402

try:
    from fastapi.testclient import TestClient
except ImportError:  # pragma: no cover
    TestClient = None


@unittest.skipIf(TestClient is None, "instale requirements.txt (fastapi) e httpx para rodar")
class TestApiPropria(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv, cls.base = subir()
        os.environ.update(FUSION_BASE_URL=cls.base, FUSION_USERNAME="usuario", FUSION_PASSWORD="senha")
        raiz = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        spec = importlib.util.spec_from_file_location("api_propria", os.path.join(raiz, "api_propria.py"))
        cls.mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(cls.mod)

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def setUp(self):
        self.mod._client = novo_client(self.base)
        self.api = TestClient(self.mod.app)

    def test_cria_fatura_traduzindo_para_o_fusion(self):
        corpo = {
            "numero": "NF-1", "fornecedor": "Fornecedor Exemplo", "site": "MATRIZ",
            "unidade_negocio": "BU Exemplo", "data": "2026-12-01",
            "linhas": [{"valor": 10, "descricao": "a", "conta_contabil": "1"},
                       {"valor": 5.5, "descricao": "b", "conta_contabil": "1"}],
        }
        r = self.api.post("/faturas", json=corpo)
        self.assertEqual(r.status_code, 201)
        import json
        enviado = json.loads(FusionFalso.recebidos[-1][2])
        self.assertEqual(enviado["InvoiceAmount"], 15.5)
        self.assertEqual(len(enviado["invoiceLines"]), 2)

    def test_valida_entrada(self):
        self.assertEqual(self.api.post("/faturas", json={"numero": "x"}).status_code, 422)

    def test_lista_fornecedores(self):
        self.assertEqual(len(self.api.get("/fornecedores").json()), 7)


if __name__ == "__main__":
    unittest.main()
