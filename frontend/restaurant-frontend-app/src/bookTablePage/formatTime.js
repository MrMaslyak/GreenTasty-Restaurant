export const formatTime = (timeRange) => {
  if (!timeRange) return "";

  const formatSingleTime = (timeStr) => {
    let [hours, minutes] = timeStr.split(':').map(Number);

    const suffix = hours >= 12 ? 'p.m.' : 'a.m.';

    hours = hours % 12;
    hours = hours ? hours : 12;

    return `${hours}:${minutes.toString().padStart(2, '0')} ${suffix}`;
  };

  const [start, end] = timeRange.split('-');

  return `${formatSingleTime(start)} - ${formatSingleTime(end)}`;
};

export const formatDateDisplay = (dateString) => {
  if (!dateString) return "";

  const date = new Date(dateString);

  if (isNaN(date.getTime())) return dateString;

  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  }).format(date);
};

export const formatTimeDisplay = (timeStr) => {
  if (!timeStr) return "Time";
  let [hours, minutes] = timeStr.split(':').map(Number);
  const suffix = hours >= 12 ? 'p.m.' : 'a.m.';
  hours = hours % 12 || 12;
  return `${hours}:${minutes.toString().padStart(2, '0')} ${suffix}`;
};

export const parseUtcTimeRange = (utcTimeRange) => {
  if (!utcTimeRange) return "";

  const [startZ, endZ] = utcTimeRange.split('-');

  const formatStrict = (timeStr) => {
    const [hours, minutes] = timeStr.replace('Z', '').trim().split(':');
    return `${hours}:${minutes}`;
  };

  return `${formatStrict(startZ)}-${formatStrict(endZ)}`;
};
