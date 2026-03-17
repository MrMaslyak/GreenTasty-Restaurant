import { usePopularDishes } from "./api";

const DishesList = () => {
  const { data, isLoading, isError } = usePopularDishes();

  if (isLoading) {
    return (<p className='text-body-bold'>Loading popular dishes...</p>);
  }

  if (isError) {
    return (<p className='text-body-bold'>Error loading dishes.</p>);
  }

  return (
    <div className='flex flex-col gap-10 w-full'>
      <h2 className='text-h2 text-neutral-900'>Most Popular Dishes</h2>

      <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
        {!isLoading && (!data || data.length === 0) ?
          (<div className='text-body-bold'>The is no specialty dishes for this locations.</div>) :
          data?.map((dish) => (
            <div
              key={dish.id}
              className='flex flex-col justify-center gap-4 p-6 w-full max-w-[316px] justify-self-center bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)] rounded-[24px]'
            >
              <div
                className="w-[196px] h-[196px] self-center rounded-full overflow-hidden shrink-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]">
                <img
                  src={dish.imageUrl}
                  alt="Fresh Strawberry Mint Salad"
                  className="w-full h-full object-cover scale-[1.07]"
                />
              </div>

              <div className='flex flex-col gap-1 w-full'>
                <p className='text-body-bold text-neutral-900'>{dish.name}</p>
                <div className='flex justify-between'>
                  <span className='text-caption text-neutral-900'>{parseInt(dish.price)} $</span>
                  <span className='text-caption text-neutral-900'>{parseInt(dish.weight)} g</span>
                </div>
              </div>
            </div>
          ))}
      </div>
    </div>
  );
};

export default DishesList;
