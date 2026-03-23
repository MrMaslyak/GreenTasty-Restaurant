import { usePopularDishes } from "./api";
import DishCard from "./DishCard";
import ListLoader from "../menuPage/ListLoader";

const DishesList = () => {
  const { data, isLoading, isError } = usePopularDishes();

  if (isError) {
    return (<p className='text-body-bold'>Error loading dishes.</p>);
  }

  return (
    <div className='flex flex-col gap-10 w-full'>
      <h2 className='text-h2 text-neutral-900'>Most Popular Dishes</h2>

      {isLoading && <ListLoader height={'min-h-[304px]'} />}
      <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
        {!isLoading && (!data || data.length === 0) ?
          (<div className='text-body-bold'>There is no popular dishes.</div>) :
          data?.map((dish, index) => (
            <DishCard dish={dish} key={dish.id} index={index} />
          ))
        }
      </div>
    </div>
  );
};

export default DishesList;
