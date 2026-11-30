import json
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
from pathlib import Path

from api import create_server


class ApiTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(dir=Path.cwd(), ignore_cleanup_errors=True)
        self.server = create_server(Path(self.temp.name) / 'test.sqlite3', port=0)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.url = f'http://127.0.0.1:{self.server.server_port}'

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join()
        self.temp.cleanup()

    def request(self, path, body, token=None, expected=200):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = f'Bearer {token}'
        req = urllib.request.Request(self.url + path, json.dumps(body).encode(), headers)
        try:
            with urllib.request.urlopen(req, timeout=5) as response:
                status, result = response.status, json.load(response)
        except urllib.error.HTTPError as e:
            status, result = e.code, json.load(e)
        self.assertEqual(status, expected, result)
        return result

    def login(self, alias='demo'):
        return self.request('/auth/login', {'alias': alias, 'password': 'Demo12345!'})['token']

    def get(self, path, token=None, expected=200):
        headers = {'Authorization': f'Bearer {token}'} if token else {}
        req = urllib.request.Request(self.url + path, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=5) as response:
                status, result = response.status, json.load(response)
        except urllib.error.HTTPError as e:
            status, result = e.code, json.load(e)
        self.assertEqual(status, expected, result)
        return result

    def record(self, id='registro-1', mutation='device:registro-1:1', scope='ANIMO', **overrides):
        now = int(time.time()*1000)
        return dict(id=id, mutationId=mutation, ambito=scope, fecha=now, modificado=now, intensidad=3,
                    elevacion=1 if scope == 'ANIMO' else -1, horasSueno=7 if scope == 'ANIMO' else None, altoRiesgo=False,
                    categoria='Neutral', contexto='Situación ficticia', estrategia='' if scope == 'ANIMO' else 'Habilidad de prueba',
                    resultado=0 if scope == 'ANIMO' else 1, nota='', objetivoId=None, editado=False, eliminado=False) | overrides

    def test_registration_and_credentials(self):
        new = self.request('/auth/register', {'alias': 'test_user', 'password': 'Password123', 'admin': True})
        self.assertFalse(new['admin'])
        self.request('/auth/register', {'alias': 'TEST_USER', 'password': 'Password123'}, expected=409)
        self.request('/auth/login', {'alias': 'test_user', 'password': 'BadPassword'}, expected=401)
        self.request('/auth/register', {'alias': 'real@email.com', 'password': 'Password123'}, expected=400)

    def test_requires_authentication(self):
        self.request('/sync', {}, expected=401)
        self.request('/sync', {}, token='invalid', expected=401)

    def test_all_four_modules_and_idempotent_retry(self):
        token = self.login()
        records = [self.record(id=f'r-{scope}', mutation=f'm-{scope}', scope=scope) for scope in ['NEURODESARROLLO', 'DBT', 'ANIMO', 'ADICCIONES']]
        first = self.request('/sync', {'registros': records}, token)
        second = self.request('/sync', {'registros': records}, token)
        self.assertEqual(len(first['registros']), 4)
        self.assertEqual(first, second)

    def test_owner_boundary_and_transaction_rollback(self):
        a, b = self.login(), self.login('contenidos_demo')
        self.request('/sync', {'registros': [self.record()]}, a)
        self.assertEqual(self.request('/sync', {}, b)['registros'], [])
        self.request('/sync', {'registros': [self.record(id='fresh', mutation='new'), self.record(mutation='foreign-change', eliminado=True)]}, b, expected=403)
        self.assertEqual(self.request('/sync', {}, b)['registros'], [])
        self.assertFalse(self.request('/sync', {}, a)['registros'][0]['eliminado'])

    def test_deleted_record_does_not_resurrect_on_retry(self):
        token = self.login()
        original = self.record()
        self.request('/sync', {'registros': [original]}, token)
        self.request('/sync', {'registros': [self.record(mutation='device:registro-1:2', eliminado=True)]}, token)
        result = self.request('/sync', {'registros': [original]}, token)
        self.assertTrue(result['registros'][0]['eliminado'])

    def test_catalog_admin_role(self):
        resource = dict(id='skill-test', mutationId='skill:1', ambito='DBT', tipo='HABILIDAD', titulo='Habilidad ficticia', contenido='Contenido de ejemplo académico', eliminado=False)
        self.request('/sync', {'recursos': [resource]}, self.login(), expected=403)
        result = self.request('/sync', {'recursos': [resource]}, self.login('contenidos_demo'))
        self.assertIn('skill-test', [r['id'] for r in result['recursos']])
        self.assertIn('skill-test', [r['id'] for r in self.request('/sync', {}, self.login())['recursos']])

    def test_predefined_goal_and_foreign_goal_rejected(self):
        a, b = self.login(), self.login('contenidos_demo')
        goals = self.request('/sync', {}, a)['objetivos']
        self.assertEqual([g['id'] for g in goals], ['objetivo-demo'])
        record = self.record(scope='ADICCIONES', objetivoId='objetivo-demo')
        response = self.request('/sync', {'registros': [record]}, a)
        self.assertEqual(response['registros'][0]['objetivoId'], 'objetivo-demo')
        self.request('/sync', {'registros': [self.record(id='foreign-goal-record', mutation='foreign-goal', scope='ADICCIONES', objetivoId='objetivo-demo')]}, b, expected=403)
        new_goal = dict(id='goal-nuevo', mutationId='goal:1', descripcion='Objetivo sintético', meta=3, estado='En curso', fecha=int(time.time()*1000), eliminado=False)
        self.request('/sync', {'objetivos': [new_goal]}, a, expected=403)

    def test_base_catalog_is_locked(self):
        token = self.login('contenidos_demo')
        parameter = dict(id='animo-categorias', mutationId='param:1', ambito='ANIMO', tipo='PARAMETRO', titulo='Categorías de ánimo', contenido='Bajo\nNeutral', eliminado=False)
        self.request('/sync', {'recursos': [parameter]}, token, expected=403)
        extra = dict(id='texto-nuevo', mutationId='texto:1', ambito='ANIMO', tipo='TEXTO', titulo='Texto nuevo', contenido='Contenido ficticio nuevo', eliminado=False)
        self.assertIn('texto-nuevo', [r['id'] for r in self.request('/sync', {'recursos': [extra]}, token)['recursos']])

    def test_invalid_fields_do_not_persist(self):
        token = self.login()
        for overrides in [{'intensidad': 5}, {'intensidad': -1}, {'elevacion': -1}, {'horasSueno': 30}, {'nota': 'x'*1001}, {'contexto': ''}, {'intensidad': True}, {'ambito': 'OTHER'}]:
            self.request('/sync', {'registros': [self.record(**overrides)]}, token, expected=400)
        self.assertEqual(self.request('/sync', {}, token)['registros'], [])

    def test_persisted_data_survives_new_server_instance(self):
        token = self.login()
        self.request('/sync', {'registros': [self.record()]}, token)
        from api import Store
        second_store = Store(Path(self.temp.name) / 'test.sqlite3')
        self.assertEqual(len(second_store.sync(token, {})['registros']), 1)


    def test_zero_means_no_symptoms_and_is_valid(self):
        token = self.login()
        result = self.request('/sync', {'registros': [self.record(intensidad=0, elevacion=0)]}, token)
        self.assertEqual(result['registros'][0]['intensidad'], 0)

    def test_last_modification_wins_and_loser_is_kept(self):
        token = self.login()
        base = int(time.time()*1000) - 10_000
        self.request('/sync', {'registros': [self.record(modificado=base + 5_000, nota='Editado en el teléfono B')]}, token)
        # El teléfono A envía después una edición más ANTIGUA: no debe reemplazar a la más reciente.
        result = self.request('/sync', {'registros': [self.record(mutation='device-a:registro-1:2', modificado=base, nota='Editado en el teléfono A')]}, token)
        self.assertEqual(result['registros'][0]['nota'], 'Editado en el teléfono B')
        from api import Store
        versions = Store(Path(self.temp.name) / 'test.sqlite3').versions('registro-1')
        self.assertIn('descartada por conflicto', [v['reason'] for v in versions])

    def test_get_catalog_for_retrofit(self):
        catalog = self.get('/catalogo')
        self.assertEqual(len(catalog), 12)
        self.assertTrue({'id', 'ambito', 'tipo', 'titulo', 'contenido'} <= set(catalog[0]))

    def test_consent_endpoints(self):
        self.assertEqual(self.get('/consentimiento')['version'], '1.0')
        token = self.login()
        self.request('/consentimiento', {'version': '1.0'}, expected=401)
        self.assertEqual(self.request('/consentimiento', {'version': '1.0', 'fecha': 1234}, token)['fecha'], 1234)
        self.request('/consentimiento', {'version': '0.1'}, token, expected=400)

    def test_changes_since_date(self):
        token = self.login()
        old = int(time.time()*1000) - 86_400_000
        self.request('/sync', {'registros': [self.record(id='viejo', mutation='m-viejo', fecha=old, modificado=old),
                                             self.record(id='nuevo', mutation='m-nuevo', scope='DBT')]}, token)
        since = old + 1
        changes = self.get(f'/registros?desde={since}', token)
        self.assertEqual([r['id'] for r in changes['registros']], ['nuevo'])
        self.get('/registros?desde=0', expected=401)


if __name__ == '__main__':
    unittest.main(verbosity=2)
