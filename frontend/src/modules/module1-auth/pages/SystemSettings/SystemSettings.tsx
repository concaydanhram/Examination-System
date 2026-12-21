import React, { useCallback, useEffect, useState } from 'react';
import { fetchSettings, updateSetting, type SystemSettingEntry } from '../../services/auditService';
import { getErrorMessage } from '../../../../utils/helpers';
import { Button, Card, CardHead, Field, Input, Spinner, Table } from '../../../../components/ui';

/** Head Admin: view and edit key/value platform settings (GET/PUT /api/settings). */
export default function SystemSettings() {
  const [settings, setSettings] = useState<SystemSettingEntry[]>([]);
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [busyKey, setBusyKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [newKey, setNewKey] = useState('');
  const [newValue, setNewValue] = useState('');

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      const list = await fetchSettings();
      setSettings(list); setDrafts({});
    } catch (err) {
      setError(getErrorMessage(err, 'Could not load settings.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void load(); }, [load]);

  const save = async (key: string, value: string) => {
    setBusyKey(key); setError(null);
    try {
      await updateSetting(key, value);
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not save the setting.'));
    } finally {
      setBusyKey(null);
    }
  };

  const add = async (e: React.FormEvent) => {
    e.preventDefault();
    const key = newKey.trim();
    if (!key) return;
    await save(key, newValue);
    setNewKey(''); setNewValue('');
  };

  const columns = [
    { key: 'key', header: 'Key', render: (s: SystemSettingEntry) => <span className="font-semibold">{s.key}</span> },
    { key: 'value', header: 'Value', render: (s: SystemSettingEntry) => (
        <Input value={drafts[s.key] ?? s.value} aria-label={`Value for ${s.key}`}
          onChange={e => setDrafts(d => ({ ...d, [s.key]: e.target.value }))} />) },
    { key: 'description', header: 'Description', render: (s: SystemSettingEntry) => s.description || '--' },
    { key: 'actions', header: '', render: (s: SystemSettingEntry) => (
        <Button size="sm" variant="primary" disabled={busyKey === s.key || drafts[s.key] === undefined || drafts[s.key] === s.value}
          onClick={() => save(s.key, drafts[s.key])}>Save</Button>) },
  ];

  return (
    <Card>
      <CardHead title="System settings" subtitle="Platform-wide configuration" />
      {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
      {loading ? <Spinner /> : (
        <Table<SystemSettingEntry & Record<string, unknown>> columns={columns as never} rows={settings as never}
          rowKey={s => s.id} empty="No settings yet. Add one below." />
      )}
      <form onSubmit={add} className="flex flex-wrap items-end gap-2 mt-4">
        <Field label="New key" className="mb-0"><Input value={newKey} onChange={e => setNewKey(e.target.value)} placeholder="e.g. exam.max_tab_switches" /></Field>
        <Field label="Value" className="mb-0"><Input value={newValue} onChange={e => setNewValue(e.target.value)} /></Field>
        <Button type="submit" variant="primary" disabled={!newKey.trim() || busyKey !== null}>Add setting</Button>
      </form>
    </Card>
  );
}
export { SystemSettings };
