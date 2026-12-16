function incrementDecimalDigits(digitsText: string): string {
  const digits = digitsText.split('');
  let carry = 1;
  for (let i = digits.length - 1; i >= 0 && carry > 0; i--) {
    const sum = Number(digits[i]) + carry;
    digits[i] = String(sum % 10);
    carry = Math.floor(sum / 10);
  }
  return (carry > 0 ? '1' : '') + digits.join('');
}

/** Decimal half-up formatting; avoids binary toFixed rounding drift (e.g. 336.535 -> 336.54). */
export function formatHalfUp(value: number, places: number): string {
  if (!Number.isFinite(value)) return '—';
  const negative = value < 0;
  const raw = Math.abs(value).toString();
  if (raw.includes('e')) return value.toFixed(places);
  const [integerPart = '0', fractionPart = ''] = raw.split('.');
  let scaled = integerPart + fractionPart.slice(0, places).padEnd(places, '0');
  const roundUpDigit = fractionPart[places];
  if (roundUpDigit !== undefined && roundUpDigit >= '5') {
    scaled = incrementDecimalDigits(scaled);
  }
  const padded = scaled.padStart(places + 1, '0');
  const head = padded.slice(0, padded.length - places);
  const tail = padded.slice(padded.length - places);
  return `${negative ? '-' : ''}${head}.${tail}`;
}
