const ListLoader = ({ height }) => {
  return (
    <div className={`flex justify-center items-center w-full ${height}`}>
      <div className="animate-spin rounded-full h-16 w-16 border-4 border-neutral-100 border-t-green-200" />
    </div>
  );
};

export default ListLoader;
