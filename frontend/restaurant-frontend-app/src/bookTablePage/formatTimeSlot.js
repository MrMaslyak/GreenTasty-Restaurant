export const formatTimeSlot = (timeRange) => {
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

export const isToday = (dateStr) => {
  const todayStr = new Date().toLocaleDateString('en-CA');
  return dateStr === todayStr;
};

export const getNextAvailableSlot = () => {
  const now = new Date();
  const currentTotalMinutes = now.getHours() * 60 + now.getMinutes();

  const allMinutes = [];
  for (let h = 10; h <= 20; h++) {
    for (let m = 0; m < 60; m += 15) {
      allMinutes.push(h * 60 + m);
    }
  }

  const nextSlotInMinutes = allMinutes.find(minutes => minutes > currentTotalMinutes);

  if (!nextSlotInMinutes) return '10:00';

  const h = Math.floor(nextSlotInMinutes / 60);
  const m = nextSlotInMinutes % 60;

  return `${h}:${m === 0 ? '00' : m}`;
};
