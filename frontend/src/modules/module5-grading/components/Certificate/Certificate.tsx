import { Button } from '../../../../components/ui/Button';
import type { CertificateRecord } from '../../services/certificateService';

type CertificateViewProps =
  | {
      certificate: CertificateRecord;
      onClose?: () => void;
    }
  | {
      certificate?: undefined;
      userName: string;
      examTitle: string;
      pct: number;
      grade: string;
      certId?: string;
      issuedAt?: string;
      issuedByName?: string;
      onPrint?: () => void;
      onBack?: () => void;
      onClose?: () => void;
    };

export function Certificate(props: CertificateViewProps) {
  const cert: CertificateRecord = props.certificate ?? {
    id: 0,
    certId: props.certId || 'PREVIEW',
    examResultId: null,
    studentId: null,
    studentName: props.userName,
    examTitle: props.examTitle,
    percentage: props.pct,
    grade: props.grade,
    issuedByName: props.issuedByName || 'TestNexus',
    issuedAt: props.issuedAt || new Date().toISOString(),
  };
  const onClose = props.onClose ?? ('onBack' in props ? props.onBack : undefined);
  const onPrint = 'onPrint' in props && props.onPrint ? props.onPrint : () => window.print();
  const issuedDate = cert.issuedAt
    ? new Date(cert.issuedAt).toLocaleDateString('en-GB', {
        day: '2-digit',
        month: 'long',
        year: 'numeric',
      })
    : 'N/A';

  return (
    <div className="mx-auto max-w-3xl">
      <div className="relative overflow-hidden rounded-2xl border-4 border-amber-500/70 bg-gradient-to-br from-amber-50 via-white to-sky-50 p-8 text-center shadow-lg print:border-2 print:shadow-none">
        <div className="pointer-events-none absolute inset-3 rounded-xl border border-dashed border-amber-400/60" />

        <div className="relative">
          <div className="text-xs font-semibold uppercase tracking-[0.28em] text-amber-700">
            TestNexus Examination System
          </div>
          <h2 className="mt-2 font-display text-3xl font-bold text-slate-900">
            Certificate of Achievement
          </h2>
          <p className="mt-4 text-sm text-slate-600">This certifies that</p>
          <div className="mt-2 font-display text-2xl font-bold text-slate-900 underline decoration-amber-400 decoration-2 underline-offset-8">
            {cert.studentName}
          </div>
          <p className="mt-4 text-sm text-slate-600">
            has successfully passed the examination
          </p>
          <div className="mt-1 font-display text-xl font-semibold text-sky-900">
            {cert.examTitle}
          </div>

          <div className="mt-6 flex flex-wrap items-center justify-center gap-6 text-sm">
            <div className="rounded-lg bg-white/80 px-4 py-2 shadow-sm">
              <div className="text-[11px] uppercase tracking-wider text-slate-500">Score</div>
              <div className="font-display text-lg font-bold text-slate-900">
                {Math.round(cert.percentage * 100) / 100}%
              </div>
            </div>
            <div className="rounded-lg bg-white/80 px-4 py-2 shadow-sm">
              <div className="text-[11px] uppercase tracking-wider text-slate-500">Grade</div>
              <div className="font-display text-lg font-bold text-emerald-700">
                {cert.grade}
              </div>
            </div>
            <div className="rounded-lg bg-white/80 px-4 py-2 shadow-sm">
              <div className="text-[11px] uppercase tracking-wider text-slate-500">Issued On</div>
              <div className="font-display text-sm font-semibold text-slate-900">{issuedDate}</div>
            </div>
          </div>

          <div className="mt-8 flex flex-wrap items-center justify-between gap-4 border-t border-slate-200 pt-4 text-xs text-slate-500">
            <div>
              Certificate ID:{' '}
              <span className="font-mono font-semibold text-slate-800">{cert.certId}</span>
            </div>
            <div>Issued by: {cert.issuedByName || 'TestNexus'}</div>
          </div>
        </div>
      </div>

      <div className="mt-4 flex justify-end gap-2 print:hidden">
        <Button variant="secondary" size="sm" onClick={onPrint}>
          Print / Save PDF
        </Button>
        {onClose && (
          <Button variant="primary" size="sm" onClick={onClose}>
            Close
          </Button>
        )}
      </div>
    </div>
  );
}

export default Certificate;
