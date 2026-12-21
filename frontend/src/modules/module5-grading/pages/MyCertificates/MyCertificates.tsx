import { useEffect, useState } from 'react';
import {
  fetchMyCertificates,
  type CertificateRecord,
} from '../../services/certificateService';
import { Certificate } from '../../components/Certificate/Certificate';
import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { Button } from '../../../../components/ui/Button';
import { getErrorMessage } from '../../../../utils/helpers';

export default function MyCertificates() {
  const [certs, setCerts] = useState<CertificateRecord[]>([]);
  const [selected, setSelected] = useState<CertificateRecord | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        setLoading(true);
        const rows = await fetchMyCertificates();
        if (active) setCerts(rows);
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Failed to load your certificates.'));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, []);

  if (selected) {
    return (
      <div className="space-y-4">
        <h1 className="font-display text-2xl font-bold text-foreground">Certificate Preview</h1>
        <Certificate certificate={selected} onClose={() => setSelected(null)} />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-foreground">My Certificates</h1>
        <p className="text-sm text-muted">View and download certificates earned from passing exams.</p>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="py-12 text-center text-sm text-muted">Loading certificates...</div>
      ) : certs.length === 0 ? (
        <div className="rounded-2xl border border-line bg-surface p-10 text-center">
          <div className="text-4xl">🎓</div>
          <div className="mt-2 font-display text-base font-bold text-foreground">No certificates yet</div>
          <p className="mt-1 text-sm text-muted">
            Once an admin or faculty member issues a certificate for a passed exam, it will appear here.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {certs.map((c) => (
            <Card key={c.id} className="flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-start justify-between gap-2">
                  <h3 className="font-display text-base font-bold text-foreground">{c.examTitle}</h3>
                  <Badge cls="b-green">Grade {c.grade}</Badge>
                </div>
                <div className="mt-2 text-xs text-muted space-y-1">
                  <div>Score: <strong className="text-foreground">{c.percentage}%</strong></div>
                  <div>Certificate ID: <span className="font-mono text-foreground">{c.certId}</span></div>
                  {c.issuedAt && (
                    <div>Issued: {new Date(c.issuedAt).toLocaleDateString('en-GB')}</div>
                  )}
                </div>
              </div>
              <div className="flex justify-end">
                <Button size="sm" variant="primary" onClick={() => setSelected(c)}>
                  View & Print
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}

export { MyCertificates };
