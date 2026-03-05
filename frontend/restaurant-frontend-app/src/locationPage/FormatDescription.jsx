export const formatDescription = (description) => {
  if (!description) return null;

  const sentences = description.split('.').map(s => s.trim()).filter(Boolean);

  const paragraphs = [
    sentences[0],
    `${sentences[1]}. ${sentences[2]}`,
    sentences[3]
  ];

  return (
    <div className='flex flex-col w-[339px] gap-3 text-body'>
      {paragraphs.map((text, index) => (
        <p key={index}>{text}.</p>
      ))}
    </div>
  );
};
