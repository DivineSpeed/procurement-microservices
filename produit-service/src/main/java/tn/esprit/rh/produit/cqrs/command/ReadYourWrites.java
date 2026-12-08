package tn.esprit.rh.produit.cqrs.command;

import lombok.extern.log4j.Log4j2;
import org.axonframework.commandhandling.CommandMessage;
import org.axonframework.commandhandling.GenericCommandMessage;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.rh.produit.cqrs.api.ProduitChange;
import tn.esprit.rh.produit.cqrs.api.WatchProduitQuery;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Sends a produit command and waits until the PROJECTION has applied the resulting event ("read your writes").
 * The projection is asynchronous (tracking event processor): without this, a client reading right after its
 * command (the Angular front reloads its list after every add/modify/delete) could miss its own change.
 * 1. subscribe to the produit's changes (subscription query, through Axon Server: the event may be projected by
 *    the other instance) and wait for the initial answer, so the subscription is live before the command leaves;
 * 2. send the command and wait for its result (refused -> CommandExecutionException, mapped to 400/404);
 * 3. wait for the change whose correlationId = the command's id (Axon copies it into the event's metadata),
 *    at most produit.cqrs.projection-timeout. Empty result = not projected in time: the caller answers 202.
 */
@Component
@Log4j2
public class ReadYourWrites {

	private final CommandGateway commands;
	private final QueryGateway queries;
	private final Duration projectionTimeout;
	private final Duration commandTimeout;

	public ReadYourWrites(CommandGateway commands, QueryGateway queries,
						  @Value("${produit.cqrs.projection-timeout:5s}") Duration projectionTimeout,
						  @Value("${produit.cqrs.command-timeout:10s}") Duration commandTimeout) {
		this.commands = commands;
		this.queries = queries;
		this.projectionTimeout = projectionTimeout;
		this.commandTimeout = commandTimeout;
	}

	public Optional<ProduitChange> send(Long idProduit, Object command) {
		CommandMessage<Object> message = GenericCommandMessage.asCommandMessage(command);
		SubscriptionQueryResult<ProduitChange, ProduitChange> watch = queries.subscriptionQuery(
				new WatchProduitQuery(idProduit), ProduitChange.class, ProduitChange.class);
		try {
			awaitSubscription(watch, message);
			sendAndWait(message);
			return awaitChange(watch, message, idProduit);
		} finally {
			watch.cancel();
		}
	}

	/** Not live = the command is NOT sent: 503 (never a 202 for a command that did not leave). */
	private void awaitSubscription(SubscriptionQueryResult<ProduitChange, ProduitChange> watch,
								   CommandMessage<?> message) {
		try {
			watch.initialResult().block(commandTimeout);
		} catch (IllegalStateException timeout) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"query bus did not answer within " + commandTimeout + ": " + message.getCommandName() + " not sent");
		}
	}

	/** The command is stored; only the projection may be late: empty = 202. */
	private Optional<ProduitChange> awaitChange(SubscriptionQueryResult<ProduitChange, ProduitChange> watch,
												CommandMessage<?> message, Long idProduit) {
		try {
			return Optional.ofNullable(watch.updates()
					.filter(update -> message.getIdentifier().equals(update.correlationId()))
					.blockFirst(projectionTimeout));
		} catch (IllegalStateException timeout) {
			// Reactor's blockFirst(Duration): "Timeout on blocking read"
			log.warn("READ-YOUR-WRITES {} for produit {}: not projected within {} -> 202",
					message.getPayloadType().getSimpleName(), idProduit, projectionTimeout);
			return Optional.empty();
		}
	}

	private void sendAndWait(CommandMessage<?> message) {
		try {
			commands.send(message).get(commandTimeout.toMillis(), TimeUnit.MILLISECONDS);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof RuntimeException runtime) {
				throw runtime;          // CommandExecutionException with its ProduitError code, Axon Server errors...
			}
			throw new CompletionException(e.getCause());
		} catch (TimeoutException e) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"no answer to " + message.getCommandName() + " within " + commandTimeout + " (outcome unknown)");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new CompletionException(e);
		}
	}
}
