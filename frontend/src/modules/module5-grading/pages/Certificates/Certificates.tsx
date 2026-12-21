import { useEffect, useState } from 'react';
import {
  fetchAllCertificates,
  verifyCertificate,
  type CertificateRecord,
} from '../../services/certificateService';
import { Certificate } from '../../components/Certificate/Certificate';
import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { Button } from '../../../../components/ui/Button';
import { getErrorMessage } from '../../../../utils/helpers';

export default function Certificates() {
  const [certs, setCerts] = useState<CertificateRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [verifyInput, setVerifyInput] = useState('');
  const [verifyError, setVerifyError] = useState<string | null>(null);
  const [preview, setPreview] = useState<CertificateRecord | null>(null);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        setLoading(true);
        const rows = await fetchAllCertificates();
        if (active) setCerts(rows);
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Failed to load certificates.'));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, []);

  const handleVerify = async () => {
    const code = verifyInput.trim();
    if (!code) return;
    try {
      setVerifyError(null);
      const found = await verifyCertificate(code);
      setPreview(found);
    } catch (err) {
      setVerifyError(getErrorMessage(err, 'Certificate not found.'));
    }
  };

  if (preview) {
    return (
      <div className="space-y-4">
        <h1 className="font-display text-2xl font-bold text-foreground">Verified Certificate</h1>
        <Certificate certificate={preview} onClose={() => setPreview(null)} />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-foreground">Certificates Management</h1>
        <p className="text-sm text-muted">Browse all issued certificates and verify any certificate ID.</p>
      </div>

      <Card>
        <div className="flex flex-wrap items-center gap-3">
          <input
            type="text"
            value={verifyInput}
            onChange={(e) => setVerifyInput(e.target.value)}
            placeholder="Enter Certificate ID (e.g. TN-2026-XXXXX-XXXX)"
            className="min-w-[260px] flex-1 rounded-xl border border-line bg-surface px-3 py-2 text-sm text-foreground"
          />
          <Button variant="primary" size="sm" onClick={handleVerify}>
            Verify Certificate
          </Button>
        </div>
        {verifyError && <div className="mt-2 text-xs text-red-600">{verifyError}</div>}
      </Card>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      <Card>
        <h2 className="font-display text-base font-bold text-foreground mb-3">
          Issued Certificates ({certs.length})
        </h2>
        {loading ? (
          <div className="py-10 text-center text-sm text-muted">Loading certificates...</div>
        ) : certs.length === 0 ? (
          <div className="py-10 text-center text-sm text-muted">
            No certificates issued yet. Issue one from the Exam Results page for a passed student.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-line text-xs uppercase text-muted">
                <tr>
                  <th className="py-2 pr-3">Certificate ID</th>
                  <th className="py-2 pr-3">Student</th>
                  <th className="py-2 pr-3">Exam</th>
                  <th className="py-2 pr-3">Score</th>
                  <th className="py-2 pr-3">Grade</th>
                  <th className="py-2 pr-3">Issued At</th>
                  <th className="py-2">Action</th>
                </tr>
              </thead>
              <tbody>
                {certs.map((c) => (
                  <tr key={c.id} className="border-b border-line/60">
                    <td className="py-2 pr-3 font-mono text-xs">{c.certId}</td>
                    <td className="py-2 pr-3 font-medium">{c.studentName}</td>
                    <td className="py-2 pr-3 text-muted">{c.examTitle}</td>
                    <td className="py-2 pr-3">{c.percentage}%</td>
                    <td className="py-2 pr-3"><Badge cls="b-green">{c.grade}</Badge></td>
                    <td className="py-2 pr-3 text-xs text-muted">
                      {c.issuedAt ? new Date(c.issuedAt).toLocaleDateString('en-GB') : '--'}
                    </td>
                    <td className="py-2">
                      <Button size="sm" variant="secondary" onClick={() => setPreview(c)}>
                        View
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}

export { Certificates };
