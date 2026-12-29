import { useState } from 'react';
import { Icon } from '../components/Icons';

interface DonationAddress {
  id: string;
  network: string;
  badge: string;
  address: string;
}

const DONATION_ADDRESSES: DonationAddress[] = [
  {
    id: 'evm',
    network: 'Etherum (also for Linea, Arbitrum, Arc, BNB Chain, Base, Monad, OP, Polygon)',
    badge: 'EVM',
    address: '0xF7ea18af362F79cA148dB1db5b963Db29728D4FE',
  },
  {
    id: 'bitcoin',
    network: 'Bitcoin',
    badge: 'BTC',
    address: 'bc1qvlujmjel3n0rdark5rqt6njt66mvcfhn7htrr8',
  },
  {
    id: 'solana',
    network: 'Solana',
    badge: 'SOL',
    address: 'ByHCG2u7bwcbvVyzXxqNKJBkpJuSfHpkSRRwvyyYnhFK',
  },
  {
    id: 'tron',
    network: 'Tron',
    badge: 'TRX',
    address: 'TMGhrVwrCnbQviQbikGo39iEkiSFeJzaGvz',
  },
  {
    id: 'stellar',
    network: 'Stellar',
    badge: 'XLM',
    address: 'GCGNVSMAAPTXBLO56MGWQZQCGLENCKW3GLNQKSOD2VAS3OJEHN3ZJ7SQ',
  },
];

async function copyText(text: string): Promise<boolean> {
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch {
    // The fallback below works when the Clipboard API is blocked.
  }

  try {
    const field = document.createElement('textarea');
    field.value = text;
    field.setAttribute('readonly', '');
    field.style.position = 'fixed';
    field.style.top = '0';
    field.style.left = '-9999px';
    field.style.opacity = '0';
    document.body.appendChild(field);
    field.focus();
    field.select();
    field.setSelectionRange(0, text.length);
    const copied = document.execCommand('copy');
    document.body.removeChild(field);
    return copied;
  } catch {
    return false;
  }
}

export function DonatePage() {
  const [copiedId, setCopiedId] = useState('');
  const [copyError, setCopyError] = useState('');

  const handleCopy = async (entry: DonationAddress) => {
    setCopyError('');
    const copied = await copyText(entry.address);
    if (copied) {
      setCopiedId(entry.id);
      window.setTimeout(() => {
        setCopiedId((current) => (current === entry.id ? '' : current));
      }, 1800);
    } else {
      setCopiedId('');
      setCopyError('Copy did not work. Select the address text and copy it by hand.');
    }
  };

  return (
    <div className="sheet donate-sheet">
      <div className="page-hero donate-hero">
        <div className="page-hero-text">
          <div className="breadcrumb">
            <a href="#/">Home</a>
            <span aria-hidden="true">/</span>
            <span>Donate</span>
          </div>
          <h1>Buy me a coffee</h1>
          <p>Support TRILORA with a coffee.</p>
        </div>
        <span className="donate-hero-icon" aria-hidden="true"><Icon name="coffee" size={30} /></span>
      </div>

      <div className="donate-grid">
        {DONATION_ADDRESSES.map((entry) => {
          const copied = copiedId === entry.id;
          return (
            <section className="donate-card" key={entry.id}>
              <div className="donate-card-head">
                <span className="donate-network-badge" aria-hidden="true">{entry.badge}</span>
                <h2>{entry.network}</h2>
              </div>
              <code className="donate-address">{entry.address}</code>
              <div className="donate-card-foot">
                <span className="donate-copy-hint">Select the address or use Copy.</span>
                <span className="donate-copy-status" role="status">{copied ? 'Address copied.' : ''}</span>
                <button
                  type="button"
                  className={`btn btn-primary btn-small donate-copy ${copied ? 'is-copied' : ''}`}
                  onClick={() => handleCopy(entry)}
                  aria-label={copied ? `Copied ${entry.network} address` : `Copy ${entry.network} address`}
                >
                  <Icon name={copied ? 'check' : 'copy'} size={12} />
                  {copied ? 'Copied' : 'Copy'}
                </button>
              </div>
            </section>
          );
        })}
      </div>

      {copyError && <p className="form-error donate-error" role="alert">{copyError}</p>}
      <p className="donate-note">Send only the matching coin on the matching network. Crypto transfers cannot be reversed.</p>
    </div>
  );
}
