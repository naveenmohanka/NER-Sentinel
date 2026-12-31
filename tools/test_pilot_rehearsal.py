import io
import unittest
from unittest.mock import Mock, patch
import pilot_rehearsal as rehearsal
from device_push import Stop

REPORT = 'fixture-report'
ALERT = '12345678-0000-0000-0000-000000000000'


class WorkflowTest(unittest.TestCase):
    def mock_server(self, approved=False):
        state = {'report': False, 'review': False, 'status': 'PENDING', 'events': []}
        def api(port, path, payload=None):
            if path == 'reports':
                if payload:
                    self.assertEqual(payload['device_id'], 'SYNTHETIC-REHEARSAL')
                    self.assertEqual(payload['lat'], 27.3314)
                    state['report'] = True
                    return {'zone_id': 'ZONE-A', 'report_id': REPORT, 'success': True}
                return [REPORT] if state['report'] else []
            if path == f'reports/{REPORT}/reviews':
                self.assertEqual(payload['status'], 'VERIFIED')
                state['review'] = True
            elif path == 'alerts':
                return [{'id': ALERT, 'reportId': REPORT, 'status': state['status'],
                         'version': 1 if state['status'] == 'PENDING' else 2}] if state['review'] else []
            elif path == 'alerts/inbox':
                return [{'id': ALERT}] if state['status'] == 'APPROVED' or approved else []
            elif path == 'alerts/delivery':
                return state['events']
            elif path == f'alerts/{ALERT}/actions':
                self.assertTrue(state['review'])
                action = payload['action']
                state['status'] = 'APPROVED' if action == 'APPROVE' else 'CANCELLED'
                state['events'].append({'kind': action, 'alert': ALERT, 'state': 'SENT'})
            else:
                self.fail(path)
        return state, api

    def test_full_rehearsal(self):
        state, api = self.mock_server()
        mock_stream = io.BytesIO()
        with patch.object(rehearsal, 'api', side_effect=api), patch.object(rehearsal, 'line', side_effect=['POSTED','REMOVED']), patch.object(rehearsal.time, 'sleep'):
            rehearsal.operation(12345, mock_stream)
        self.assertEqual(state['status'], 'CANCELLED')
        self.assertEqual([x['kind'] for x in state['events']], ['APPROVE','CANCEL'])
        self.assertEqual(mock_stream.getvalue().decode(), f'WORKFLOW {ALERT}\nCANCEL\n')

    def test_refuses_nonempty_inbox(self):
        state, api = self.mock_server(approved=True)
        # Simulate pre-existing reports in the database.
        state['report'] = True
        with patch.object(rehearsal, 'api', side_effect=api), self.assertRaisesRegex(Stop, 'not empty'):
            rehearsal.operation(12345, io.BytesIO())
        self.assertEqual(state['events'], [])

class LocalRuntimeTest(unittest.TestCase):
    def test_browser_permission_failure_keeps_manual_workflow_running(self):
        with patch.object(rehearsal.webbrowser, 'open', side_effect=PermissionError):
            rehearsal.show_dashboard('http://127.0.0.1:12345/#reports')

    def test_locked_temporary_files_do_not_mask_workflow_error(self):
        with patch.object(rehearsal.tempfile, 'mkdtemp', return_value='test-scratch'), \
             patch.object(rehearsal.shutil, 'rmtree', side_effect=PermissionError), \
             patch.object(rehearsal.time, 'sleep'), \
             self.assertRaisesRegex(Stop, 'original workflow error'):
            with rehearsal.rehearsal_directory():
                raise Stop('original workflow error')

    def test_windows_stops_only_its_own_service_tree(self):
        process = Mock(pid=123)
        process.poll.side_effect = [None, 0]
        with patch.object(rehearsal.os, 'name', 'nt'), patch.object(rehearsal.sp, 'run') as run:
            rehearsal.stop_service(process, 'dashboard')
        run.assert_called_once_with(['taskkill.exe', '/PID', '123', '/T', '/F'],
                                    capture_output=True, timeout=15)
        process.terminate.assert_not_called()
