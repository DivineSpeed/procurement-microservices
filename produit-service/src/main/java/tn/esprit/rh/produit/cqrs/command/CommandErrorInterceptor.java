package tn.esprit.rh.produit.cqrs.command;

import lombok.extern.log4j.Log4j2;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.MessageHandlerInterceptor;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.springframework.stereotype.Component;
import tn.esprit.rh.produit.cqrs.api.ProduitError;

/**
 * Around every produit command handled by this instance (registered on the command bus by Axon's
 * InterceptorAutoConfiguration, which collects MessageHandlerInterceptor beans):
 * a refused command becomes a CommandExecutionException whose "details" is a ProduitError code.
 * Why: with Axon Server, the command may come from the OTHER instance; only the message and the serialized details
 * cross the network, not the exception type. The caller's REST layer maps the code to 404 / 400.
 * Wraps the aggregate loading too: unknown id = AggregateNotFoundException, deleted = AggregateDeletedException.
 */
@Component
@Log4j2
public class CommandErrorInterceptor implements MessageHandlerInterceptor<CommandMessage<?>> {

	@Override
	public Object handle(UnitOfWork<? extends CommandMessage<?>> unitOfWork, InterceptorChain chain) throws Exception {
		try {
			return chain.proceed();
		} catch (ProduitException e) {
			log.info("COMMAND {} refused: {} ({})", unitOfWork.getMessage().getCommandName(), e.getMessage(), e.getError());
			throw new CommandExecutionException(e.getMessage(), null, e.getError().name());
		} catch (AggregateNotFoundException e) {
			// also AggregateDeletedException (a subclass): a deleted produit is "not found" for the API
			String message = "Produit " + e.getAggregateIdentifier() + " not found";
			log.info("COMMAND {} refused: {}", unitOfWork.getMessage().getCommandName(), message);
			throw new CommandExecutionException(message, null, ProduitError.NOT_FOUND.name());
		}
	}
}
