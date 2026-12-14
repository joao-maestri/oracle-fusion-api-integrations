import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from fusion_falso import FusionFalso, novo_client, subir  # noqa: E402

import base64  # noqa: E402
import io  # noqa: E402
import json  # noqa: E402
import zipfile  # noqa: E402

from fusion_client import erp  # noqa: E402


class TestFbdi(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv, cls.base = subir()

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def test_monta_payload_e_le_status(self):
        client = novo_client(self.base)
        zip_bytes = erp.montar_zip({"ApInvoicesInterface.csv": "1,BU Exemplo\n"})
        req_id = erp.importar_bulk(client, zip_bytes, "carga.zip", "fin$/payables$/import$", "/job,APXIIMPT", "#NULL")
        self.assertEqual(req_id, "987654")
        payload = json.loads(FusionFalso.recebidos[-1][2])
        self.assertEqual(payload["OperationName"], "importBulkData")
        with zipfile.ZipFile(io.BytesIO(base64.b64decode(payload["DocumentContent"]))) as zf:
            self.assertEqual(zf.read("ApInvoicesInterface.csv"), b"1,BU Exemplo\n")
        self.assertEqual(erp.aguardar_job(client, req_id, intervalo=0), "SUCCEEDED")


if __name__ == "__main__":
    unittest.main()
