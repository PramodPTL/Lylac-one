package com.salesmanager.core.business.configuration;

import java.io.Serializable;

import org.hibernate.HibernateException;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.IntegralDataTypeHolder;
import org.hibernate.id.enhanced.AccessCallback;
import org.hibernate.id.enhanced.Optimizer;
import org.hibernate.sql.ast.tree.expression.Expression;

/**
 * Keeps the identifier values of the {@code @TableGenerator}s (table {@code SM_SEQUENCER})
 * exactly as Hibernate 5 generated them with {@code hibernate.id.new_generator_mappings=false}.
 *
 * <p>Hibernate 5 mapped {@code @TableGenerator} to {@code MultipleHiLoPerTableGenerator}: the
 * {@code SEQ_COUNT} column holds the next "hi" value, it is incremented by 1 per block, and the
 * ids of a block are {@code hi * allocationSize + lo} ({@code lo} from 0, or from 1 when
 * {@code hi} is 0). Hibernate 6 removed that generator and its setting; its
 * {@code org.hibernate.id.enhanced.TableGenerator} with the default pooled optimizer reads the
 * same column as the upper end of a block, which would hand out ids that already exist.</p>
 *
 * <p>This optimizer is registered with {@code hibernate.id.optimizer.pooled.preferred}, so
 * Hibernate 6 uses it for every {@code @TableGenerator} with {@code allocationSize > 1}. With
 * {@code hibernate.id.generator.stored_last_used=true} (the Hibernate 6 default), the table
 * generator reads {@code V}, stores {@code V + 1} and passes {@code V + 1} here, so the block
 * uses {@code hi = V}: the same value, the same stored update and the same ids as Hibernate 5,
 * on an existing database and on an empty one.</p>
 *
 * <p>Generators with {@code allocationSize = 1} do not use an optimizer; see
 * {@code DataConfiguration}.</p>
 */
public class LegacyHiLoTableOptimizer implements Optimizer {

	private final Class<?> returnClass;
	private final int incrementSize;

	private IntegralDataTypeHolder lastSourceValue;
	private IntegralDataTypeHolder hi;
	private long lo;

	/**
	 * @param returnClass   identifier type
	 * @param incrementSize the {@code allocationSize} of the {@code @TableGenerator}
	 */
	public LegacyHiLoTableOptimizer(Class<?> returnClass, int incrementSize) {
		if (returnClass == null) {
			throw new HibernateException("return class is required");
		}
		if (incrementSize < 2) {
			throw new HibernateException("increment size must be at least 2 for " + getClass().getName());
		}
		this.returnClass = returnClass;
		this.incrementSize = incrementSize;
		this.lo = incrementSize; // forces a new block on the first call
	}

	@Override
	public synchronized Serializable generate(AccessCallback callback) {
		if (lo > incrementSize - 1) {
			lastSourceValue = callback.getNextValue();
			// stored_last_used: the value passed in is the stored value + 1; Hibernate 5 used the stored value
			IntegralDataTypeHolder hiValue = lastSourceValue.copy().subtract(1);
			lo = hiValue.eq(0) ? 1 : 0;
			hi = hiValue.multiplyBy(incrementSize);
		}
		return hi.copy().add(lo++).makeValue();
	}

	@Override
	public synchronized IntegralDataTypeHolder getLastSourceValue() {
		return lastSourceValue;
	}

	@Override
	public int getIncrementSize() {
		return incrementSize;
	}

	@Override
	public boolean applyIncrementSizeToSourceValues() {
		// the table value moves by 1 per block, as in Hibernate 5
		return false;
	}

	/** Hibernate 7: forget the current block (for example after the schema manager truncates the tables). */
	@Override
	public synchronized void reset() {
		lastSourceValue = null;
		hi = null;
		lo = incrementSize; // forces a new block on the next call
	}

	/**
	 * Hibernate 7 calls this only to compute ids inside the SQL of an HQL/JPQL {@code insert ... select}
	 * on an entity whose id comes from this generator. The application issues no such statement, so the
	 * legacy hi/lo arithmetic is not ported to SQL; failing loudly is safer than generating other ids.
	 */
	@Override
	public Expression createLowValueExpression(Expression databaseValue, SessionFactoryImplementor sessionFactory) {
		throw new HibernateException("insert ... select with a generated id is not supported by " + getClass().getName());
	}

	public Class<?> getReturnClass() {
		return returnClass;
	}

}
